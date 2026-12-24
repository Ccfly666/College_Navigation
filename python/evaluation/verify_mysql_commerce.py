"""Read/write acceptance check ONLY against a disposable college_navigation_stage_* database.
Launch the app against that database, then pass --database and --base-url.
This script never uses real user credentials; it creates v2buyerA/B fixture accounts in the stage.
"""

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import configuration
from pathlib import Path
import urllib.request,urllib.error,http.cookiejar,json,concurrent.futures,os,re,subprocess,time,argparse
R=Path(__file__).resolve().parents[2];(R/'runtime/output').mkdir(parents=True,exist_ok=True);parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--database',required=True);parser.add_argument('--base-url',default='http://localhost:18083');args=parser.parse_args()
if not re.fullmatch(r'college_navigation_stage_[A-Za-z0-9_]+',args.database):raise SystemExit('Refusing to create fixtures in a non-stage database')
base=args.base_url;props=configuration();env=os.environ.copy();env['MYSQL_PWD']=props['spring.datasource.password']
def sql(q):return subprocess.run(['mysql','--default-character-set=utf8mb4','-u',props['spring.datasource.username'],'-D',args.database,'--batch','--skip-column-names','-e',q],env=env,capture_output=True,check=True).stdout.decode('utf-8').strip()
def call(path,body=None,cookie=None,method=None):
 data=json.dumps(body).encode() if body is not None else None
 req=urllib.request.Request(base+path,data=data,method=method or ('POST' if body is not None else 'GET'),headers={'Content-Type':'application/json',**({'Cookie':cookie} if cookie else {})})
 try:
  with urllib.request.urlopen(req,timeout=25) as response:return response.status,json.load(response)
 except urllib.error.HTTPError as e:return e.code,json.load(e)
def login(user):
 jar=http.cookiejar.CookieJar();opener=urllib.request.build_opener(urllib.request.HTTPCookieProcessor(jar));req=urllib.request.Request(base+'/identify',data=json.dumps({'username':user,'password':'test_only'}).encode(),headers={'Content-Type':'application/json'})
 with opener.open(req,timeout=20) as r:assert json.load(r)['code']==1
 return '; '.join(c.name+'='+c.value for c in jar)
# Fixture cleanup is restricted to the two named test accounts, in a disposable stage only.
sql("DELETE FROM shop_order_item WHERE order_id IN (SELECT id FROM shop_order WHERE owner IN('v2buyerA','v2buyerB')); DELETE FROM backend_outbox WHERE aggregate_key IN(SELECT order_no FROM shop_order WHERE owner IN('v2buyerA','v2buyerB')); DELETE FROM shop_order WHERE owner IN('v2buyerA','v2buyerB'); DELETE FROM shopcar WHERE owner IN('v2buyerA','v2buyerB'); DELETE FROM goods WHERE id IN(90001,90002); DELETE FROM user WHERE username IN('v2buyerA','v2buyerB');")
for name in ('v2buyerA','v2buyerB'):
 assert call('/signin',{'username':name,'password':'test_only','identify':'学生','sex':'男','phone':'','email':''})[1]['code']==1
sql("UPDATE user SET money=1000.00 WHERE username='v2buyerA'; INSERT INTO goods(id,sku,name,money,sold,resource,src,type,category) VALUES(90001,'TEST-V2-ONE','并发验证商品',19.90,0,5,'book1.png','书籍','理学'),(90002,'TEST-V2-TWO','超时验证商品',9.90,0,2,'book2.png','书籍','理学');")

a,b=login('v2buyerA'),login('v2buyerB');assert call('/getusername',cookie=a)[1]['username']=='v2buyerA';assert call('/getusername',cookie=b)[1]['username']=='v2buyerB';assert call('/api/cart')[0]==401
# The preceding run may have populated a cache for this fixture ID; mutations below invalidate it.
assert call('/api/catalog/products/90001')[0]==200
# This fixture's existing cache is cleared through an actual order transition, avoiding test-only cache APIs.
def order(i):return call('/api/orders',{'requestKey':'mysql_stock_'+str(i),'items':[{'productId':90001,'quantity':1}]},a)
with concurrent.futures.ThreadPoolExecutor(max_workers=12) as pool:results=list(pool.map(order,range(20)))
success=[r[1]['data'] for r in results if r[0]==200];codes={str(code):sum(1 for r in results if r[0]==code) for code,_ in results}
assert len(success)==5,(len(success),codes)
assert sql('SELECT resource FROM goods WHERE id=90001')=='0';assert call('/api/catalog/products/90001')[1]['data']['resource']==0
first=success[0];retry=call('/api/orders',{'requestKey':first['request_key'],'items':[{'productId':90001,'quantity':1}]},a);assert retry[1]['data']['order_no']==first['order_no'];assert call('/api/orders/'+first['order_no'],cookie=b)[0]==404
for i in range(2):assert call('/api/orders/'+first['order_no']+'/cancel',{},a)[0]==200
assert sql('SELECT resource FROM goods WHERE id=90001')=='1'
paid=success[1]['order_no'];assert call('/api/orders/'+paid+'/simulate-pay',{},a)[1]['data']['status']=='PAID';call('/api/orders/'+paid+'/simulate-pay',{},a);assert sql('SELECT sold FROM goods WHERE id=90001')=='1';assert call('/api/orders/'+paid+'/cancel',{},a)[0]==409
status,timeout=call('/api/orders',{'requestKey':'mysql_timeout_1','items':[{'productId':90002,'quantity':1}]},a);assert status==200,timeout;number=timeout['data']['order_no']
sql("UPDATE shop_order SET expires_at='2000-01-01 00:00:00' WHERE order_no='"+number+"'")
for i in range(40):
 state=call('/api/orders/'+number,cookie=a)[1]['data']['status']
 if state=='EXPIRED':break
 time.sleep(.2)
assert state=='EXPIRED',state;assert sql('SELECT resource FROM goods WHERE id=90002')=='2'
report={'database':args.database,'parallel_requests':20,'success':len(success),'http_statuses':codes,'stock_never_negative':True,'cache_stock_invalidation':True,'same_key_retry_one_order':True,'ownership':True,'duplicate_cancel_one_restore':True,'duplicate_payment_one_sale':True,'scheduled_timeout_restock':True,'rabbitmq_live_test':False}
(R/'runtime/output/mysql-commerce-verification.json').write_text(json.dumps(report,indent=2),encoding='utf-8');print(json.dumps(report))
