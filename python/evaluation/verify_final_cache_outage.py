"""Final JAR, real MySQL, unreachable Redis: read-only volunteer fallback HTTP proof."""
import json,subprocess,time,urllib.request

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import ROOT

def query(base):
    body={'score_province':'贵州','examMode':'3+1+2','firstSubject':'物理','secondarySubjects':['化学','生物'],'score':600,'dataYear':2026,'school_province':'全部','school_level':'全部','pageNum':1,'pageSize':7,'sort':'scoreDesc'}
    req=urllib.request.Request(base+'/start_select',data=json.dumps(body).encode(),headers={'Content-Type':'application/json'})
    with urllib.request.urlopen(req,timeout=20) as r:return json.load(r)

def main():
    expected=query('http://127.0.0.1:18086');assert expected['code']==1 and expected['data']['total']>0
    with (ROOT/'runtime/output/final-cache-outage-app.log').open('wb') as log:
        app=subprocess.Popen(['java','-jar',str(ROOT/'runtime/College_Navigation.jar'),'--server.port=18091','--spring.redis.port=6390','--backend.jobs.enabled=false','--backend.rabbit.enabled=false'],cwd=str(ROOT.parent),stdout=log,stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW)
        try:
            for _ in range(180):
                try:
                    with urllib.request.urlopen('http://127.0.0.1:18091/getquestiones',timeout=2):break
                except OSError:time.sleep(.25)
            one=query('http://127.0.0.1:18091');two=query('http://127.0.0.1:18091');assert one==two==expected
            report={'passed':True,'final_jar':True,'database':'college_navigation','writes':False,'unreachable_redis_port':6390,'http_queries':2,'same_as_healthy_redis_response':True,'matching_records':one['data']['total']}
            (ROOT/'runtime/output/final-cache-outage.json').write_text(json.dumps(report,indent=2),encoding='utf8');print(json.dumps(report),flush=True)
        finally:app.terminate();app.wait(timeout=20)

if __name__=='__main__':main()
