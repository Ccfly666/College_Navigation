"""Scoped real MySQL/HTTP acceptance against the existing isolated database.
Run after migration and JAR start on 18089. --cleanup removes only IDs recorded by this script.
No formal-database writes. No credentials or tokens are printed/saved.
"""
import argparse, concurrent.futures, hashlib, json, uuid
from decimal import Decimal
import requests

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import connect, ROOT

DB='college_navigation_stage_20261208_224634_verified'
BASE='http://127.0.0.1:18089'
FOLDER=ROOT/'runtime/output/LEGACY_FEATURE_20261210'
MANIFEST=FOLDER/'fixtures.json'
NAMES=['lg1210a','lg1210b','lg1210adm']
PASSWORD='Legacy2026!'

def save(path,data):path.write_text(json.dumps(data,ensure_ascii=False,indent=2,default=str),encoding='utf-8')
def api(user):
    session=requests.Session()
    r=session.post(BASE+'/identify',json={'username':user,'password':PASSWORD},timeout=20)
    r.raise_for_status();assert r.json()['code']==1
    return session
def call(session,method,path,body=None,expected=200):
    r=session.request(method,BASE+path,json=body,timeout=25)
    assert r.status_code==expected,(method,path,r.status_code,r.text[:180])
    return r.json()
def cleanup():
    m=json.loads(MANIFEST.read_text(encoding='utf-8'))
    assert m['database']==DB and m['users']==NAMES
    with connect(DB) as con:
        with con.cursor() as cur:
            cur.execute('SELECT id,order_no FROM shop_order WHERE owner IN (%s,%s,%s)',NAMES);orders=cur.fetchall()
            for order in orders:
                cur.execute('DELETE FROM shop_order_item WHERE order_id=%s',(order['id'],))
                cur.execute("DELETE FROM backend_outbox WHERE event_type='ORDER_TIMEOUT' AND aggregate_key=%s",(order['order_no'],))
            for user in NAMES:
                cur.execute('DELETE FROM shop_order WHERE owner=%s',(user,))
                cur.execute('DELETE FROM shopcar WHERE owner=%s',(user,))
                cur.execute('DELETE FROM wallet_transaction WHERE username=%s',(user,))
                cur.execute('DELETE FROM comment_reaction WHERE username=%s',(user,))
                cur.execute('DELETE FROM user_comment WHERE username=%s',(user,))
                for table,column in [('aibehavior','username'),('questionbehavior','username'),('userbehavior','user')]:
                    cur.execute('DELETE FROM '+table+' WHERE `'+column+'`=%s',(user,))
                cur.execute('DELETE FROM user WHERE username=%s',(user,))
            cur.execute('DELETE FROM goods WHERE id=%s AND sku=%s',(m['product_id'],m['sku']))
            con.commit()
            remaining={}
            for table,column in [('user','username'),('user_comment','username'),('comment_reaction','username'),('wallet_transaction','username'),('shop_order','owner'),('shopcar','owner')]:
                cur.execute('SELECT COUNT(*) n FROM '+table+' WHERE '+column+' IN (%s,%s,%s)',NAMES);remaining[table]=cur.fetchone()['n']
            cur.execute('SELECT COUNT(*) n FROM goods WHERE id=%s',(m['product_id'],));remaining['fixture_product']=cur.fetchone()['n']
            cur.execute('SELECT COUNT(*) n FROM comment_reaction r LEFT JOIN user_comment c ON c.id=r.comment_id WHERE c.id IS NULL');remaining['orphan_reactions']=cur.fetchone()['n']
    assert not any(remaining.values()),remaining
    save(FOLDER/'cleanup.json',{'database':DB,'users':NAMES,'orders_removed':len(orders),'remaining':remaining,'formal_database_written':False})
    print('Scoped fixtures cleaned:',len(orders),'orders; remaining=0')

def run():
    assert not MANIFEST.exists(),'Fixture manifest exists; inspect before rerun'
    with connect(DB) as con:
        with con.cursor() as cur:
            cur.execute('SELECT COUNT(*) n FROM user WHERE username IN (%s,%s,%s)',NAMES);assert cur.fetchone()['n']==0
    guest=requests.Session()
    for name in NAMES:
        r=call(guest,'POST','/signin',{'username':name,'password':PASSWORD,'identify':'学生','sex':'未知','phone':'','email':''});assert r['code']==1
    sku='lg-'+uuid.uuid4().hex
    with connect(DB) as con:
        with con.cursor() as cur:
            cur.execute("UPDATE user SET identify='管理员' WHERE username=%s",(NAMES[2],))
            cur.execute("INSERT INTO goods(name,money,src,sold,resource,type,category,sku,active,version) VALUES('历史功能验收书籍',60.00,'book1.png',0,20,'书籍','工学',%s,1,0)",(sku,));product=cur.lastrowid
            cur.execute("INSERT INTO user_comment(username,identify,comment,emotion,good,bad,time,src,major) VALUES(%s,'学生','钱包与评论持久化验收专用记录',1,1000,3,'2026-12-10 22:00:00','icon (1)','计算机')",(NAMES[0],));comment=cur.lastrowid
            con.commit()
    manifest={'database':DB,'users':NAMES,'product_id':product,'sku':sku,'comment_id':comment,'formal_database_written':False}
    save(MANIFEST,manifest)
    a,b,admin=[api(n) for n in NAMES];checks=[]
    def ok(name):checks.append(name)
    def wallet(session=a):return call(session,'GET','/api/wallet')['data']
    def money():return Decimal(str(wallet()['balance']))
    def create(key=None):return call(a,'POST','/api/orders',{'requestKey':key or uuid.uuid4().hex,'items':[{'productId':product,'quantity':1}]})['data']['order_no']
    def pay(no,expected=200,session=a):return call(session,'POST','/api/orders/'+no+'/wallet-pay',expected=expected)
    def count(sql,args=()):
        with connect(DB) as con:
            with con.cursor() as cur:cur.execute(sql,args);return cur.fetchone()['n']
    call(guest,'GET','/api/wallet',expected=401);call(guest,'PUT',f'/api/comments/{comment}/reaction',{'state':1},401);ok('Anonymous wallet/reaction denied')
    assert 'chance' not in call(a,'POST','/getusername') and 'v' not in call(a,'POST','/getusername');ok('Retired membership/chance not exposed')
    payload={'amount':'100.10','requestKey':'mysql_recharge_once'}
    with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:
        list(pool.map(lambda _:call(a,'POST','/api/wallet/recharge',payload),range(12)))
    assert money()==Decimal('100.10');assert wallet()['total']==1;ok('12 concurrent recharge retries credit exactly 100.10 once')
    call(a,'POST','/api/wallet/recharge',dict(payload,amount='101.10'),409)
    for amount in ['0','-1','1.001','10000.01']:
        call(a,'POST','/api/wallet/recharge',{'amount':amount,'requestKey':'bad_mysql_key'},400)
    ok('Changed payload and four illegal amounts rejected')
    assert Decimal(str(wallet(b)['balance']))==0
    assert Decimal(str(call(a,'GET','/api/wallet?username=lg1210b')['data']['balance']))==Decimal('100.10');ok('Wallet identity comes from authentication')
    first=create();pay(first,404,b)
    with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:list(pool.map(lambda _:pay(first),range(10)))
    assert money()==Decimal('40.10');assert wallet()['total']==2;ok('10 concurrent payment retries debit once; wrong owner denied')
    second=create();pay(second,409);assert money()==Decimal('40.10');ok('Insufficient balance leaves pending order and wallet unchanged')
    call(a,'POST','/api/wallet/recharge',{'amount':'20.00','requestKey':'mysql_recharge_second'});third=create()
    def attempt(no):
        r=a.post(BASE+'/api/orders/'+no+'/wallet-pay',timeout=20);assert r.status_code in [200,409];return r.status_code
    with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:codes=list(pool.map(attempt,[second,third]))
    assert sorted(codes)==[200,409] and money()==Decimal('0.10');ok('Different orders compete safely for one wallet; balance 0.10')
    call(a,'POST','/api/wallet/recharge',{'amount':'200.00','requestKey':'mysql_recharge_ui'})
    expired=create()
    with connect(DB) as con:
        with con.cursor() as cur:cur.execute("UPDATE shop_order SET expires_at='2000-01-01' WHERE order_no=%s",(expired,))
        con.commit()
    assert pay(expired)['data']['status']=='EXPIRED' and money()==Decimal('200.10');ok('Expired order restores stock without wallet debit')
    rollback=create();before=wallet();trigger='trg_legacy_wallet_test'
    with connect(DB,True) as con:
        with con.cursor() as cur:
            cur.execute("CREATE TRIGGER "+trigger+" BEFORE INSERT ON wallet_transaction FOR EACH ROW BEGIN IF NEW.business_id='"+rollback+"' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='injected ledger rejection'; END IF; END")
    try:
        pay(rollback,500)
    finally:
        with connect(DB,True) as con:
            with con.cursor() as cur:cur.execute('DROP TRIGGER '+trigger)
    after=wallet();assert before['balance']==after['balance'] and before['total']==after['total'];assert call(a,'GET','/api/orders/'+rollback)['data']['status']=='PENDING';ok('Real MySQL ledger failure rolls back debit/order/payment reference')
    path=f'/api/comments/{comment}/reaction'
    for state,good,bad in [(1,1001,3),(1,1001,3),(-1,1000,4),(0,1000,3),(0,1000,3)]:
        r=call(a,'PUT',path,{'state':state})['data'];assert (r['good'],r['bad'],r['reaction'])==(good,bad,state)
    with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:list(pool.map(lambda _:call(a,'PUT',path,{'state':1}),range(12)))
    r=call(b,'PUT',path,{'state':-1})['data'];assert r['good']==1001 and r['bad']==4
    assert count('SELECT COUNT(*) n FROM comment_reaction WHERE comment_id=%s',(comment,))==2;ok('Toggle/cancel/switch/retry/12 concurrent reactions preserve one relation per user')
    r=call(a,'POST','/get_comment',{'name':'计算机','pageNum':1,'pageSize':10})['data'];row=next(x for x in r['records'] if x['id']==comment);assert row['reaction']==1 and row['good']==1001;ok('Comment list restores own reaction and aggregate counts')
    call(a,'PUT',path,{'state':2},400);call(a,'PUT','/api/comments/2147483647/reaction',{'state':1},404)
    call(a,'PUT','/api/profile',{'money':9999},400);ok('Invalid/missing reactions and profile wallet mutation rejected')
    # Verify cascade using a separate fixture comment; keep the main one for UI review.
    with connect(DB) as con:
        with con.cursor() as cur:
            cur.execute('INSERT INTO user_comment(username,identify,comment,emotion,good,bad,time,src,major) SELECT username,identify,comment,emotion,good,bad,time,src,major FROM user_comment WHERE id=%s',(comment,));deletion=cur.lastrowid
        con.commit()
    call(a,'PUT',f'/api/comments/{deletion}/reaction',{'state':1});call(admin,'POST','/admin_deletecomment',{'id':deletion})
    assert count('SELECT COUNT(*) n FROM comment_reaction WHERE comment_id=%s',(deletion,))==0;ok('Authenticated admin deletion cascades reaction rows')
    save(FOLDER/'mysql-http.json',{'database':DB,'base':BASE,'checks':checks,'passed':len(checks),'jar_sha256':hashlib.sha256((ROOT/'runtime/College_Navigation.jar').read_bytes()).hexdigest(),'formal_database_written':False})
    print('Real MySQL/HTTP checks passed:',len(checks))

if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('--cleanup',action='store_true');args=p.parse_args()
    cleanup() if args.cleanup else run()
