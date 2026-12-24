"""Final JAR + real MySQL + RabbitMQ TTL/DLQ, scanner disabled, isolated fixture only.
Stop the stage app's expiration scanner before running. No production writes/queue purge.
"""
import argparse,base64,json,os,re,subprocess,time,urllib.request,urllib.error,uuid

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import ROOT,connect,configuration

DB='college_navigation_stage_20261208_224634_verified'
BASE='http://127.0.0.1:18090'
def api(path,body=None,cookie=None,base=BASE):
    req=urllib.request.Request(base+path,data=json.dumps(body).encode() if body is not None else None,headers={'Content-Type':'application/json',**({'Cookie':cookie} if cookie else {})})
    with urllib.request.urlopen(req,timeout=15) as r:return json.load(r),r.headers
def management(path,body=None):
    req=urllib.request.Request('http://127.0.0.1:15673/api/'+path,data=json.dumps(body).encode() if body is not None else None,headers={'Content-Type':'application/json','Authorization':'Basic '+base64.b64encode(b'guest:guest').decode()})
    with urllib.request.urlopen(req,timeout=15) as r:return json.load(r)
def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--product-id',type=int,default=90003);parser.add_argument('--user',default='mqfinal');parser.add_argument('--database',default=DB);args=parser.parse_args()
    product=args.product_id;assert 90000<=product<100000 and re.fullmatch(r'mqfinal\d*',args.user) and len(args.user)<=10
    assert re.fullmatch(r'college_navigation_stage_[A-Za-z0-9_]+',args.database)
    c=connect(args.database,True);q=c.cursor();q.execute("SELECT order_no FROM shop_order WHERE owner='v2buyerA' AND status='PENDING'");old=[r['order_no'] for r in q.fetchall()]
    # Expire only acceptance fixtures now, avoiding long-TTL messages ahead of this test.
    if old:
        q.executemany("UPDATE shop_order SET expires_at='2000-01-01 00:00:00' WHERE order_no=%s",[(x,) for x in old])
    q.execute('SELECT sku,resource FROM goods WHERE id=%s',(product,));existing=q.fetchone();sku='FINAL-MQ-ONLY-'+str(product)
    if existing:assert existing['sku']==sku and existing['resource']==4,'Fixture already has orders; inspect before rerunning'
    else:q.execute("INSERT INTO goods(id,sku,name,money,sold,resource,src,type,category) VALUES(%s,%s,'Final MQ fixture',10,0,4,'book1.png','书籍','理学')",(product,sku))
    env=os.environ.copy();env['SPRING_DATASOURCE_URL']=re.sub(r'^(jdbc:mysql://[^/]+/)[^?]+',lambda m:m[1]+args.database,configuration()['spring.datasource.url']);env['REDIS_PORT']='6389'
    common=['java','-jar',str(ROOT/'runtime/College_Navigation.jar'),'--server.port=18090','--backend.jobs.enabled=true','--backend.jobs.expire.enabled=false','--backend.jobs.dispatch-ms=200','--backend.order.timeout-seconds=6','--backend.rabbit.enabled=true','--spring.rabbitmq.port=5673','--spring.rabbitmq.username=guest','--spring.rabbitmq.password=guest']
    log=(ROOT/'runtime/output/final-mq-mysql-app.log').open('wb');app=None
    def start(listeners):
        p=subprocess.Popen(common+['--spring.rabbitmq.listener.simple.auto-startup='+str(listeners).lower()],cwd=str(ROOT.parent),env=env,stdout=log,stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW)
        for _ in range(180):
            try:api('/getquestiones');return p
            except OSError:time.sleep(.25)
        raise RuntimeError('MQ JAR failed to start')
    def status(no):q.execute('SELECT status FROM shop_order WHERE order_no=%s',(no,));return q.fetchone()['status']
    def stock():q.execute('SELECT resource FROM goods WHERE id=%s',(product,));return q.fetchone()['resource']
    try:
        app=start(False)
        result,_=api('/signin',{'username':args.user,'password':'finaltest_only','identify':'学生','sex':'男','phone':'','email':''});assert result['code']==1
        result,h=api('/identify',{'username':args.user,'password':'finaltest_only'});assert result['code']==1;cookie=h.get('Set-Cookie').split(';',1)[0]
        def order(label):
            result,_=api('/api/orders',{'requestKey':'final_mq_'+label+'_'+uuid.uuid4().hex,'items':[{'productId':product,'quantity':1}]},cookie);return result['data']['order_no']
        no=order('expire');paid=order('paid');cancelled=order('cancel')
        api('/api/orders/'+paid+'/simulate-pay',{},cookie);api('/api/orders/'+cancelled+'/cancel',{},cookie)
        for _ in range(100):
            q.execute("SELECT status,attempts FROM backend_outbox WHERE event_type='ORDER_TIMEOUT' AND aggregate_key=%s",(no,));outbox=q.fetchone()
            if outbox and outbox['status']=='SENT':break
            time.sleep(.1)
        assert outbox['status']=='SENT';assert status(no)=='PENDING'
        dead=None
        for _ in range(120):
            messages=management('queues/%2F/college.order.close.v2/get',{'count':50,'ackmode':'ack_requeue_true','encoding':'auto','truncate':10000})
            dead=next((x for x in messages if x['payload'].strip('"')==no),None)
            if dead:break
            time.sleep(.1)
        assert dead is not None,'No broker-dead-lettered fixture message'
        death=dead['properties']['headers']['x-death'][0];assert death['reason']=='expired' and death['queue']=='college.order.wait.v2'
        assert status(no)=='PENDING' and stock()==2,'Order must remain pending with scanner/listeners disabled'
        app.terminate();app.wait(timeout=20);app=start(True)
        for _ in range(100):
            if status(no)=='EXPIRED':break
            time.sleep(.1)
        assert status(no)=='EXPIRED' and stock()==3
        for number in [no,no,paid,cancelled]:
            assert management('exchanges/%2F/amq.default/publish',{'properties':{'content_type':'text/plain','headers':{'__TypeId__':'java.lang.String'}},'routing_key':'college.order.close.v2','payload':number,'payload_encoding':'string'})['routed']
        time.sleep(1)
        assert stock()==3 and status(paid)=='PAID' and status(cancelled)=='CANCELLED'
        report={'passed':True,'database':args.database,'product_id':product,'final_jar':True,'real_mysql':True,'real_redis':True,'real_rabbitmq':True,'automatic_db_expiration_scan':False,'outbox':outbox,'x_death':death,'pending_before_listener':True,'expired_after_listener':True,'stock_after_timeout_and_paid':3,'duplicate_messages_no_double_restore':True,'paid_order_preserved':True,'cancelled_order_preserved':True,'failure_retry_and_db_fallback':'Separately executed RabbitLiveTest real-broker outage/recovery and real-MySQL verify_mysql_commerce.py scanner case; not attributed to this normal message path.'}
        (ROOT/'runtime/output/final-mq-mysql.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf8');print(json.dumps(report),flush=True)
    finally:
        if app:app.terminate();app.wait(timeout=20)
        log.close();c.close()

if __name__=='__main__':main()
