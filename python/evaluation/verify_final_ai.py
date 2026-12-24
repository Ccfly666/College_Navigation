"""Final JAR AI acceptance: two free cloud calls OR controlled local SSE + real 60s Redis limit.
All authentication uses explicit isolated fixture accounts, never production accounts.
"""
import argparse,hashlib,json,os,re,subprocess,threading,time,urllib.request,urllib.error,uuid
from http.server import BaseHTTPRequestHandler,ThreadingHTTPServer
from pathlib import Path
import websocket

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import ROOT,configuration

def call(base,path,body=None,cookie=None):
    req=urllib.request.Request(base+path,data=json.dumps(body).encode() if body is not None else None,headers={'Content-Type':'application/json',**({'Cookie':cookie} if cookie else {})})
    with urllib.request.urlopen(req,timeout=15) as r:return json.load(r),r.headers

def login(base,user):
    data,headers=call(base,'/identify',{'username':user,'password':'test_only'})
    assert data['code']==1,'isolated fixture login failed'
    return headers.get('Set-Cookie').split(';',1)[0]

def socket(base,cookie):
    ws=websocket.create_connection(base.replace('http://','ws://')+'/AI_chat',cookie=cookie,origin=base,timeout=60,http_no_proxy=['127.0.0.1','localhost'])
    ready=json.loads(ws.recv());assert ready['type']=='ready' and ready['configured'];assert ready['model']=='glm-4-flash-250414'
    return ws

def ask(ws,question):
    rid='final_'+uuid.uuid4().hex;start=time.monotonic();ws.send(json.dumps({'requestId':rid,'content':question,'username':'ignored-client-identity'}));frames=[];parts=[]
    for _ in range(2000):
        e=json.loads(ws.recv());assert e.get('requestId')==rid
        frames.append({'type':e['type'],'elapsed':round(time.monotonic()-start,4),'characters':len(e.get('content',''))})
        if e['type']=='delta':parts.append(e['content'])
        if e['type'] in ['done','error']:break
    if e['type']=='done':
        delta=[f for f in frames if f['type']=='delta'];assert len(delta)>1 and delta[0]['elapsed']<frames[-1]['elapsed'];assert frames[0]['type']=='start';assert ''.join(parts).strip()
    return {'frames':frames,'answer':''.join(parts),'terminal':e['type'],'code':e.get('code'),'retryAfterMs':e.get('retryAfterMs')}

def cloud(base):
    cookie=login(base,'v2buyerA');ws=socket(base,cookie)
    try:
        turns=[ask(ws,q) for q in ['请用约100字分三条介绍计算机专业通常学习的课程，不提供分数或录取建议。','请接着概括刚才第二条课程会练习什么，约30字。']]
        assert all(x['terminal']=='done' for x in turns)
        report={'passed':True,'upstream':'real free GLM cloud','model':'glm-4-flash-250414','turns':turns,'requests':2,'same_connection':True}
        (ROOT/'runtime/output/final-ai-cloud.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf8');print(json.dumps({'cloud_passed':True,'requests':2,'delta_counts':[sum(f['type']=='delta' for f in x['frames']) for x in turns]}),flush=True)
    finally:ws.close()

def mock():
    requests=[]
    class Handler(BaseHTTPRequestHandler):
        def log_message(self,*args):pass
        def do_POST(self):
            assert self.headers.get('Authorization')=='Bearer fixture-final-ai-only'
            requests.append(json.loads(self.rfile.read(int(self.headers['Content-Length']))))
            self.send_response(200);self.send_header('Content-Type','text/event-stream;charset=UTF-8');self.end_headers()
            for content in ['课程','说明']:
                self.wfile.write(('data: '+json.dumps({'choices':[{'delta':{'content':content}}]})+'\n\n').encode());self.wfile.flush();time.sleep(.08)
            self.wfile.write(b'data: {"choices":[{"delta":{},"finish_reason":"stop"}]}\n\ndata: [DONE]\n\n');self.wfile.flush()
    server=ThreadingHTTPServer(('127.0.0.1',0),Handler);threading.Thread(target=server.serve_forever,daemon=True).start()
    env=os.environ.copy();env['SPRING_DATASOURCE_URL']=re.sub(r'^(jdbc:mysql://[^/]+/)[^?]+',lambda m:m[1]+'college_navigation_stage_20261208_224634_verified',configuration()['spring.datasource.url']);env['REDIS_PORT']='6389'
    scope='final-ai-'+uuid.uuid4().hex;base='http://127.0.0.1:18089';connections=[]
    with (ROOT/'runtime/output/final-ai-mock-app.log').open('wb') as log:
        app=subprocess.Popen(['java','-jar',str(ROOT/'runtime/College_Navigation.jar'),'--server.port=18089','--backend.jobs.enabled=false','--backend.rabbit.enabled=false','--backend.ai.endpoint=http://127.0.0.1:'+str(server.server_port)+'/chat/completions','--backend.ai.api-key=fixture-final-ai-only','--backend.cache.scope='+scope],cwd=str(ROOT.parent),env=env,stdout=log,stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW)
        try:
            for _ in range(180):
                try:call(base,'/getquestiones');break
                except (OSError,urllib.error.URLError):time.sleep(.25)
            alice=login(base,'v2buyerA');bob=login(base,'v2buyerB');one=socket(base,alice);two=socket(base,alice);other=socket(base,bob);connections=[one,two,other]
            for i in range(5):assert ask(one if i<3 else two,'controlled-'+str(i))['terminal']=='done'
            rejected=ask(one,'sixth-rejected');assert rejected['code']=='AI_USER_RATE_LIMIT';assert len(requests)==5
            assert ask(other,'other-user')['terminal']=='done';assert len(requests)==6
            key='college:ai:rate:v1:env_'+hashlib.sha256(scope.encode()).hexdigest()[:16]+':'+hashlib.sha256(b'v2buyerA').hexdigest()
            cli=ROOT/'runtime/redis/redis-cli.exe'
            def redis(*args):return subprocess.run([str(cli),'-p','6389','--raw',*args],check=True,capture_output=True).stdout.decode().strip()
            assert redis('ZCARD',key)=='5';ttl=int(redis('PTTL',key));assert 50000<ttl<=60000
            assert len(requests[0]['messages'])==2 and len(requests[1]['messages'])==4
            print('MOCK + REAL REDIS: five accepted across two sockets, sixth rejected, another user accepted; waiting for the actual 60-second window.',flush=True)
            end=time.monotonic()+rejected['retryAfterMs']/1000+.3
            while time.monotonic()<end:time.sleep(min(1,end-time.monotonic()))
            assert ask(one,'window-recovered')['terminal']=='done';assert len(requests)==7
            report={'passed':True,'upstream':'controlled local SSE; no cloud requests','final_jar':True,'window_ms':60000,'limit':5,'shared_user_across_sockets':True,'sixth_rejected_before_upstream':True,'different_user_isolated':True,'real_redis_zcard':5,'ttl_after_five_ms':ttl,'window_recovered':True,'upstream_requests':len(requests),'multi_turn_messages':[len(r['messages']) for r in requests],'scope':scope}
            (ROOT/'runtime/output/final-ai-mock-rate.json').write_text(json.dumps(report,indent=2),encoding='utf8');print(json.dumps(report),flush=True)
        finally:
            for ws in connections:ws.close()
            app.terminate();app.wait(timeout=20);server.shutdown();server.server_close()

if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--mode',choices=['cloud','mock'],required=True);p.add_argument('--base-url',default='http://127.0.0.1:18087');a=p.parse_args()
    cloud(a.base_url) if a.mode=='cloud' else mock()
