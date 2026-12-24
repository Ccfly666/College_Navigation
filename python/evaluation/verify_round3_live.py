"""Actual JWT/resource/MySQL/Redis smoke checks; writes only in an existing stage database.
No backups, no real credentials, and no AI model request. Stop the app before migrating passwords.
"""

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import configuration
from pathlib import Path
import argparse, json, urllib.request, urllib.error, subprocess, re, os, socket, base64, struct, time
R=Path(__file__).resolve().parents[2]
p=argparse.ArgumentParser(description=__doc__);p.add_argument('--database',required=True);p.add_argument('--base-url',default='http://localhost:18083');args=p.parse_args()
assert re.fullmatch(r'college_navigation_stage_[A-Za-z0-9_]+',args.database),'Stage database required'
props=configuration()
env=os.environ.copy();env['MYSQL_PWD']=props['spring.datasource.password'];base=args.base_url

def sql(query):
 result=subprocess.run(['mysql','--default-character-set=utf8mb4','-u',props['spring.datasource.username'],'-D',args.database,'-N','-B'],input=query.encode('utf-8'),env=env,capture_output=True)
 if result.returncode:raise RuntimeError('MySQL verification statement failed (details omitted to protect credentials)')
 return result.stdout.decode('utf-8').strip()

def call(path,body=None,token=None,method=None,cookie=None):
 headers={'Content-Type':'application/json'}
 if token:headers['Authorization']='Bearer '+token
 if cookie:headers['Cookie']=cookie
 request=urllib.request.Request(base+path,data=json.dumps(body,ensure_ascii=False).encode('utf-8') if body is not None else None,headers=headers,method=method or ('POST' if body is not None else 'GET'))
 try:
  with urllib.request.urlopen(request,timeout=20) as response:return response.status,json.load(response),response.headers
 except urllib.error.HTTPError as e:return e.code,json.load(e),e.headers

def ws(path,cookie=None):
 address=urllib.parse.urlparse(base);key=base64.b64encode(os.urandom(16)).decode()
 request='GET '+path+' HTTP/1.1\r\nHost: '+address.netloc+'\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: '+key+'\r\nSec-WebSocket-Version: 13\r\nOrigin: '+base+'\r\n'+('Cookie: '+cookie+'\r\n' if cookie else '')+'\r\n'
 with socket.create_connection((address.hostname,address.port or 80),timeout=10) as connection:
  connection.sendall(request.encode('ascii'));response=connection.recv(16384);status=int(response.split(b' ',2)[1])
  if status==101:
   mask=os.urandom(4);payload=struct.pack('!H',1000);connection.sendall(bytes([0x88,0x82])+mask+bytes(b^mask[i%4] for i,b in enumerate(payload)))
   try:connection.recv(16384)
   except socket.timeout:pass
  return status

checks=[]
def passed(label):checks.append(label);print('PASS: '+label,flush=True)
try:
 # Only these test names are cleaned; original stage records and production data are not touched.
 sql("DELETE FROM user_comment WHERE username IN('r3buyer','r3admin','r3added'); DELETE FROM user WHERE username IN('r3buyer','r3admin','r3added');")
 profile={'username':'r3buyer','password':'Round3Demo!','identify':'学生','phone':'12345678901','email':'r3@example.com','sex':'男'}
 assert call('/signin',profile)[1]['code']==1
 assert sql("SELECT COUNT(*) FROM user WHERE username='r3buyer' AND CHAR_LENGTH(password)=60")== '1'
 status,login,headers=call('/identify',{'username':'r3buyer','password':'Round3Demo!'})
 assert status==200 and login['code']==1;token=login['data']['token'];cookie=headers.get('Set-Cookie').split(';',1)[0]
 assert call('/getusername',token=token)[1]['username']=='r3buyer'
 assert 'password' not in call('/getusername',token=token)[1]
 assert call('/getusername',token=token+'bad')[0]==401
 assert call('/api/cart')[0]==401
 assert call('/admin_getusers',{},token)[0]==403
 passed('real MySQL registration/hash, JWT-only identity, invalid token and user/admin isolation')
 sql("INSERT INTO user(username,password,v,money,chance,identify,sex,phone,email,src,time,status) SELECT 'r3admin',password,0,0,5,'管理员',sex,phone,email,src,CURRENT_DATE,'正常' FROM user WHERE username='r3buyer'")
 admin=call('/identify',{'username':'r3admin','password':'Round3Demo!'})[1]['data']['token']
 users=call('/admin_getusers',{'pageNum':1,'pageSize':5},admin)[1]
 assert users['records'] and all('password' not in user for user in users['records'])
 new=dict(profile,username='r3added',src='icon (1)');assert call('/admin_adduser',new,admin)[1]==1
 assert call('/identify',{'username':'r3added','password':'Round3Demo!'})[1]['code']==1
 passed('real MySQL administrator creates hashed account; admin list omits password')
 before=call('/api/admin/cache/metrics',token=admin)[1]['data']['hits']
 q={'score_province':'河北','major':'物化生','school_province':'全部','school_level':'全部','score':600,'pageNum':1,'pageSize':5,'sort':'scoreAsc'}
 first=call('/start_select',q)[1]['data'];same=call('/start_select',q)[1]['data'];q['pageNum']=2;second=call('/start_select',q)[1]['data']
 assert first['total']>5 and len(first['records'])==5 and second['pageNum']==2 and first['records']!=second['records'] and first==same
 assert call('/api/admin/cache/metrics',token=admin)[1]['data']['hits']>before
 passed('real MySQL filtered/sorted pagination and real Redis cache hit')
 assert call('/getquestiones')[1]['sum']==124
 assert call('/oldtestscore')[0]==200
 answers=[1]*124;result=call('/sumbit_questiones',{'answer_choose':answers})[1];assert result['typerate']==[100]*6 and len(result['studythink'])==4
 assert call('/sumbit_questiones',{'answer_choose':[1]*123})[0]==400
 assert call('/getmajor_ability',{'name':'金融'})[1]==call('/getmajor_ability',{'name':'金融学'})[1]
 assert call('/gethot_job_salary',{'name':'计算机类'})[1]
 passed('JAR resources from another working directory; exact questionnaire groups; finance alias and salary statistics')
 comment={'username':'r3admin','major':'计算机类','comment':'测试专业就业前景好'}
 assert call('/submit_comment',comment,token)[1]==1
 assert sql("SELECT COUNT(*) FROM user_comment WHERE username='r3buyer' AND comment='测试专业就业前景好' AND emotion IN(0,1)")=='1'
 comment['comment']='好'*201;assert call('/submit_comment',comment,token)[0]==400
 passed('JVM sentiment prediction, MySQL comment write, trusted author and 200-character limit')
 assert ws('/AI_chat')==401 and ws('/chat')==401
 assert ws('/AI_chat',cookie)==101 and ws('/chat',cookie)==101
 passed('AI/chat WebSocket session handshake compatibility; no model messages or paid API requests')
 assert call('/logout',{},token,cookie=cookie)[1]['code']==1
 assert call('/getusername',cookie=cookie)[0]==401
 assert call('/getusername',token=token)[0]==200
 passed('logout clears server session; signed JWT lifetime remains explicit without blacklist')
finally:
 sql("DELETE FROM user_comment WHERE username IN('r3buyer','r3admin','r3added'); DELETE FROM user WHERE username IN('r3buyer','r3admin','r3added');")
report={'date':'2026-12-09','database':args.database,'base_url':base,'checks_passed':checks,'fixture_accounts_removed':True,'ai_model_invoked':False}
(R/'runtime/output/round3-live-verification.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
