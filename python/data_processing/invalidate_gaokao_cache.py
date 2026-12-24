"""Invalidate only volunteer/reference epochs using the application's existing Lua protocol.
No FLUSHDB, no product/order namespace changes. Run after a successful import.
"""

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import configuration
import argparse,hashlib,json,os,re,subprocess
from pathlib import Path
from gaokao_common import ROOT

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--database',default='college_navigation');p.add_argument('--port',type=int,default=int(os.environ.get('REDIS_PORT','6379')));p.add_argument('--cli',default=str(ROOT/'runtime/redis/redis-cli.exe'));a=p.parse_args()
    if not re.fullmatch(r'[A-Za-z0-9_]+',a.database):raise ValueError('Invalid database')
    props=configuration()
    scope=os.environ.get('SPRING_DATASOURCE_URL',props['spring.datasource.url']);scope=re.sub(r'^(jdbc:mysql://[^/]+/)[^?]+',lambda m:m[1]+a.database,scope)
    scope=os.environ.get('BACKEND_CACHE_SCOPE',scope)
    digest=hashlib.sha256(scope.encode()).hexdigest()[:16]
    lua="local v=redis.call('incr',KEYS[1]); local keys=redis.call('smembers',KEYS[2]); for _,k in ipairs(keys) do redis.call('del',k) end; redis.call('del',KEYS[2]); return v"
    result={}
    for ns in ['volunteer','reference']:
        prefix='cn:v2:{env_'+digest+'_'+ns+'}:'
        call=subprocess.run([a.cli,'-h',os.environ.get('REDIS_HOST','127.0.0.1'),'-p',str(a.port),'EVAL',lua,'2',prefix+'epoch',prefix+'keys'],capture_output=True,check=True)
        reply=call.stdout.decode().strip()
        if not reply.isdigit():raise RuntimeError('Cache invalidation failed: '+reply)
        result[ns]=int(reply)
    (ROOT/'runtime/output'/f'gaokao-cache-{a.database}.json').write_text(json.dumps({'database':a.database,'port':a.port,'epochs':result,'other_namespaces_unchanged':True},indent=2),encoding='utf-8')
    print(json.dumps(result))

if __name__=='__main__':main()
