"""One real free-model streaming WebSocket acceptance run against the existing stage app.
No production data writes and no key values are read or printed by this test client.
"""
from pathlib import Path
import argparse,json,urllib.request,time,uuid,websocket
R=Path(__file__).resolve().parents[2];p=argparse.ArgumentParser(description=__doc__);p.add_argument('--base-url',default='http://127.0.0.1:18087');args=p.parse_args();base=args.base_url
request=urllib.request.Request(base+'/identify',data=json.dumps({'username':'v2buyerA','password':'test_only'}).encode(),headers={'Content-Type':'application/json'})
with urllib.request.urlopen(request,timeout=15) as r:
 assert json.load(r)['code']==1,'Isolated fixture login failed';cookie=r.headers.get('Set-Cookie').split(';',1)[0]
with urllib.request.urlopen(urllib.request.Request(base+'/api/ai/status',headers={'Cookie':cookie}),timeout=10) as r:
 status=json.load(r)['data'];assert status['configured'],'AI key must be configured on the server';assert status['model']=='glm-4-flash-250414','Do not test a different/paid model'
ws=websocket.create_connection(base.replace('http://','ws://').replace('https://','wss://')+'/AI_chat',cookie=cookie,origin=base,timeout=60,http_no_proxy=['127.0.0.1','localhost'])
report={'date':'2026-12-10','model':status['model'],'upstream':'real cloud, not test service','frames':[],'success':False}
try:
 ready=json.loads(ws.recv());assert ready['type']=='ready' and ready['configured'];id='live_'+uuid.uuid4().hex;start=time.monotonic()
 ws.send(json.dumps({'requestId':id,'username':'ignored-client-name','content':'请用约150字分三条介绍计算机专业通常学习的课程内容，不提供分数线或录取建议。'},ensure_ascii=False));parts=[]
 for _ in range(2000):
  event=json.loads(ws.recv());assert event.get('requestId')==id;kind=event.get('type');elapsed=round(time.monotonic()-start,4)
  report['frames'].append({'type':kind,'elapsed_seconds':elapsed,'characters':len(event.get('content',''))})
  if kind=='error':report['error_code']=event.get('code');raise RuntimeError('AI stream returned '+str(event.get('code')))
  if kind=='delta':parts.append(event['content'])
  if kind=='done':break
 assert report['frames'][0]['type']=='start' and report['frames'][-1]['type']=='done'
 deltas=[e for e in report['frames'] if e['type']=='delta'];assert len(deltas)>1 and deltas[0]['elapsed_seconds']<report['frames'][-1]['elapsed_seconds']
 report['delta_count']=len(deltas);report['answer']=''.join(parts);report['success']=True;assert report['answer'].strip()
finally:
 ws.close();(R/'runtime/output/ai-concurrency-real-stream.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
print(json.dumps({'success':report['success'],'model':report['model'],'delta_count':report['delta_count'],'first_delta_seconds':deltas[0]['elapsed_seconds'],'done_seconds':report['frames'][-1]['elapsed_seconds']}))
