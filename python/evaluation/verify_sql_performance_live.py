"""Minimal real-MySQL checkout regression. Writes ONLY to an explicit stage DB.
Only the ledger's newly created account, products, cart/order rows are cleaned.
Catalog invalidation events are retained; main production database is never written.
"""
import argparse,json,uuid

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import connect,ROOT
import requests
def main():
    p=argparse.ArgumentParser();p.add_argument('--database',required=True);p.add_argument('--base-url',default='http://127.0.0.1:18087');a=p.parse_args();assert a.database.startswith('college_navigation_stage_')
    c=connect(a.database,True);s=requests.Session();user='sq'+uuid.uuid4().hex[:6];sku='SQLPERF-'+uuid.uuid4().hex[:12];ids=[];numbers=[];checks=[];out=ROOT/'runtime/output/mysql-performance/live-checkout.json'
    def api(path,body=None,status=200):
        r=s.post(a.base_url+path,json=body,timeout=20) if body is not None else s.get(a.base_url+path,timeout=20)
        assert r.status_code==status,(path,r.status_code,r.text[:150]);return r.json()
    try:
        with c.cursor() as q:q.execute('SELECT COUNT(*) n FROM user WHERE username=%s',(user,));assert q.fetchone()['n']==0
        assert api('/signin',{'username':user,'password':'test_only','identify':'学生','sex':'男','phone':'','email':''})['code']==1
        assert api('/identify',{'username':user,'password':'test_only'})['code']==1;assert api('/getusername')['username']==user;checks.append('real registration/login/session')
        api('/admin_getusers',{},403);checks.append('ordinary user admin access rejected')
        with c.cursor() as q:
            for n in range(6):
                q.execute("INSERT INTO goods(sku,name,money,resource,sold,src,type,category) VALUES(%s,%s,0.01,2,0,'book1.png','书籍','理学')",(sku+'-'+str(n),'SQL优化专用商品'+str(n)));ids.append(q.lastrowid)
        for id in ids:api('/api/cart/items',{'productId':id,'quantity':1})
        cart=api('/api/cart')['data'];cartids=[v['cart_id'] for v in cart if v['id'] in ids];assert len(cartids)==6
        body={'requestKey':'sqlperf_'+uuid.uuid4().hex,'cartIds':cartids};order=api('/api/orders',body)['data'];number=order['order_no'];numbers.append(number);assert len(order['items'])==6 and str(order['total_amount']) in ['0.06','0.0600000000'];checks.append('six-item real MySQL cart checkout')
        assert api('/api/orders',body)['data']['order_no']==number;checks.append('retry after consumed cart returns same order')
        with c.cursor() as q:q.execute('SELECT resource FROM goods WHERE sku LIKE %s ORDER BY id',(sku+'%',));assert [v['resource'] for v in q.fetchall()]==[1]*6
        assert api('/api/orders/'+number+'/cancel',{})['data']['status']=='CANCELLED';api('/api/orders/'+number+'/cancel',{})
        with c.cursor() as q:q.execute('SELECT resource FROM goods WHERE sku LIKE %s ORDER BY id',(sku+'%',));assert [v['resource'] for v in q.fetchall()]==[2]*6
        checks.append('stock reserved once and restored once by repeated cancel')
    finally:
        with c.cursor() as q:
            q.execute('SELECT order_no,id FROM shop_order WHERE owner=%s',(user,));orders=q.fetchall();numbers=[v['order_no'] for v in orders]
            for v in orders:q.execute('DELETE FROM shop_order_item WHERE order_id=%s',(v['id'],));q.execute("DELETE FROM backend_outbox WHERE event_type='ORDER_TIMEOUT' AND aggregate_key=%s",(v['order_no'],))
            q.execute('DELETE FROM shop_order WHERE owner=%s',(user,));q.execute('DELETE FROM shopcar WHERE owner=%s',(user,));q.execute('DELETE FROM goods WHERE sku LIKE %s',(sku+'%',));q.execute('DELETE FROM user WHERE username=%s',(user,))
            remaining={}
            for table,key in [('shop_order','owner'),('shopcar','owner'),('user','username')]:q.execute('SELECT COUNT(*) n FROM '+table+' WHERE '+key+'=%s',(user,));remaining[table]=q.fetchone()['n']
            q.execute('SELECT COUNT(*) n FROM goods WHERE sku LIKE %s',(sku+'%',));remaining['goods']=q.fetchone()['n']
        c.close();out.write_text(json.dumps({'database':a.database,'checks':checks,'account':user,'products':ids,'orders':numbers,'remaining_fixture_rows':remaining,'catalog_invalidation_events_retained':True,'main_database_writes':False,'passed':len(checks)==5 and not any(remaining.values())},ensure_ascii=False,indent=2),encoding='utf8')
    assert len(checks)==5 and not any(remaining.values());print('PASS real MySQL six-item checkout/retry/cancel; fixture cleanup complete')
if __name__=='__main__':main()
