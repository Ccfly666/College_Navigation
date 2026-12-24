"""AB/BA warm paired SQL checks, including a no-secondary-index control.
Original pre-change plans/timings remain in before/sql-results.json.
IGNORE INDEX only recreates the original comment-table access path in this
secondary check; it is never added to application SQL.
"""
import json,time,math,statistics

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import ROOT,connect
from benchmark_mysql_performance import canonical,stats
OUT=ROOT/'runtime/output/mysql-performance'
OUT.mkdir(parents=True, exist_ok=True)
def main():
    b={r['name']:r for r in json.loads((OUT/'before/sql-results.json').read_text(encoding='utf8'))['results']}
    a={r['name']:r for r in json.loads((OUT/'after/sql-results.json').read_text(encoding='utf8'))['results']}
    c=connect(autocommit=True);results=[]
    with c.cursor() as q:
        for name in ['year_asc_count','all_years_count','region','school_region','comment_page','comment_count','catalog_filter']:
            old=b[name]['sql'];new=a[name]['sql'];args=a[name]['args']
            if name.startswith('comment_'):old=old.replace('FROM user_comment','FROM user_comment IGNORE INDEX(idx_comment_major_good)')
            samples={'before':[],'after':[]};fingerprints=set();plans={};counters={}
            for i in range(55):
                for phase,sql in ([('before',old),('after',new)] if i%2 else [('after',new),('before',old)]):
                    start=time.perf_counter_ns();q.execute(sql,args);rows=q.fetchall();elapsed=(time.perf_counter_ns()-start)/1e6;fingerprints.add(canonical(rows))
                    if i>=5:samples[phase].append(elapsed)
            assert len(fingerprints)==1,name
            for phase,sql in [('before',old),('after',new)]:
                q.execute('EXPLAIN '+sql,args);plan=q.fetchall();q.execute('EXPLAIN ANALYZE '+sql,args);tree=q.fetchall();plans[phase]={'explain':plan,'analyze':tree}
                q.execute("SHOW SESSION STATUS WHERE Variable_name IN ('Created_tmp_tables','Created_tmp_disk_tables','Sort_rows','Handler_read_key')");pre={v['Variable_name']:int(v['Value']) for v in q.fetchall()};q.execute(sql,args);q.fetchall();q.execute("SHOW SESSION STATUS WHERE Variable_name IN ('Created_tmp_tables','Created_tmp_disk_tables','Sort_rows','Handler_read_key')");post={v['Variable_name']:int(v['Value']) for v in q.fetchall()};counters[phase]={k:post[k]-v for k,v in pre.items()}
            results.append({'name':name,'sql_before':old,'sql_after':new,'args':args,'paired_alternating_AB_BA':True,'warmup_rounds':5,'repetitions':50,'equal_result_sha256':next(iter(fingerprints)),'timing':{k:stats(v) for k,v in samples.items()},'samples_ms':samples,'plans':plans,'session_counters':counters,'index_control':'old comment query ignores only new index to recreate original access; all others use same current schema'})
    c.close();(OUT/'paired-results.json').write_text(json.dumps({'database':'college_navigation','results':results},ensure_ascii=False,indent=2,default=str),encoding='utf8');print(json.dumps([{'name':r['name'],'timing':r['timing'],'counters':r['session_counters']} for r in results],ensure_ascii=False))
if __name__=='__main__':main()
