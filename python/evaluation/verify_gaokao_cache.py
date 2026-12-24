"""Real Redis hit and epoch-invalidation verification; never changes business data."""

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import configuration
import hashlib,json,re,subprocess,sys,urllib.request
from pathlib import Path
from gaokao_common import ROOT

def main():
    cli=str(ROOT/'runtime/redis/redis-cli.exe')
    def redis(*args):return subprocess.run([cli,'-p','6389','--raw',*args],capture_output=True,check=True).stdout.decode().replace('\\r\\n','\n').strip()
    def scan(pattern):
        cursor='0';keys=[]
        while True:
            reply=redis('SCAN',cursor,'MATCH',pattern,'COUNT','1000').splitlines()
            cursor=reply[0];keys.extend(reply[1:])
            if cursor=='0':return keys
    def hits():return int(next(line.split(':')[1] for line in redis('INFO','stats').splitlines() if line.startswith('keyspace_hits:')))
    props=configuration()
    scope=hashlib.sha256(props['spring.datasource.url'].encode()).hexdigest()[:16]
    prefix='cn:v2:{env_'+scope+'_volunteer}:'
    q={'score_province':'贵州','examMode':'3+1+2','firstSubject':'物理','secondarySubjects':['化学','生物'],'score':600,'dataYear':2025,'school_level':'全部','school_province':'全部','pageNum':1,'pageSize':9,'sort':'scoreDesc'}
    def call():
        request=urllib.request.Request('http://127.0.0.1:18086/start_select',data=json.dumps(q).encode(),headers={'Content-Type':'application/json'})
        with urllib.request.urlopen(request) as f:return json.load(f)
    first=call();before_hits=hits();second=call();after_hits=hits();assert first==second and after_hits>before_hits
    old_epoch=redis('GET',prefix+'epoch') or '0';old_keys=scan(prefix+'data:'+old_epoch+':*');assert old_keys
    # Snapshot other namespace values as digests without exposing cached contents.
    def unrelated():
        keys=scan('cn:v2:*');out={}
        for key in keys:
            if '_volunteer}' in key or '_reference}' in key or key.endswith(':lock') or key.endswith(':keys'):continue
            typ=redis('TYPE',key)
            if typ=='string':out[key]=hashlib.sha256(redis('GET',key).encode()).hexdigest()
        return out
    other_before=unrelated()
    subprocess.run([sys.executable,str(ROOT/'scripts/invalidate_gaokao_cache.py'),'--database','college_navigation','--port','6389'],check=True,capture_output=True)
    new_epoch=redis('GET',prefix+'epoch');assert int(new_epoch)>int(old_epoch)
    assert all(redis('EXISTS',key)=='0' for key in old_keys)
    third=call();assert third==first;new_keys=scan(prefix+'data:'+new_epoch+':*');assert new_keys
    assert other_before==unrelated()
    report={'passed':True,'redis_port':6389,'cache_hit_delta':after_hits-before_hits,'old_epoch':old_epoch,'new_epoch':new_epoch,'old_registered_data_keys_removed':len(old_keys),'rebuilt_keys':len(new_keys),'database_result_unchanged':True,'unrelated_namespace_values_unchanged':True}
    (ROOT/'runtime/output/gaokao-cache-verification.json').write_text(json.dumps(report,indent=2),encoding='utf-8');print(json.dumps(report))

if __name__=='__main__':main()
