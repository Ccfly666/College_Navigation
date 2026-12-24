"""Bounded read-only SQL/HTTP benchmark; preserves both phases and every sample.
Run SQL phases against the same database; no Redis involvement in SQL timings.
HTTP closed-loop workers are local observations, not production capacity claims.
"""
from pathlib import Path
import argparse,concurrent.futures,hashlib,json,math,re,statistics,time,threading
import requests

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import ROOT,connect
OUT=ROOT/'runtime/output/mysql-performance'
OUT.mkdir(parents=True, exist_ok=True)
def stats(values):
    a=sorted(values)
    return {'n':len(a),'mean_ms':statistics.mean(a),'p50_ms':statistics.median(a),'p95_ms':a[max(0,math.ceil(.95*len(a))-1)]}
def canonical(rows):
    return hashlib.sha256(json.dumps(rows,sort_keys=True,ensure_ascii=False,default=str,separators=(',',':')).encode()).hexdigest()
def sql_cases(phase):
    configs=[('year_asc','河北',2025,1,600,'全部',2021,0),('year_default','河北',2026,1,600,'全部',2021,0),('all_years','河北',None,1,600,'全部',2021,0),('region','河北',2025,1,650,'江苏',2021,0),('deep','贵州',2025,1,650,'全部',2024,200),('history','河北',2025,7,600,'全部',2021,0)]
    cases=[]
    for name,province,year,option,score,region,first,offset in configs:
        sql=(OUT/phase/(name+'.sql')).read_text(encoding='utf8')
        params={'q.score_province':province,'q.dataYear':year,'q.score':score,'q.school_province':region,'q.school_level':'全部','firstExamYear':first}
        names=re.findall(r'#\{([^}]+)\}',sql);args=[params[n] for n in names];sql=re.sub(r'#\{[^}]+\}','%s',sql)
        cases.append({'name':name,'sql':sql+' LIMIT 10 OFFSET '+str(offset),'args':args,'kind':'page'})
        if name in ['year_asc','all_years']:
            # PageHelper default count for the original UNION; no final ORDER BY needed.
            base=sql[:sql.rfind(' ORDER BY ')]
            custom=OUT/phase/(name+'_count.sql')
            count_sql=custom.read_text(encoding='utf8') if custom.exists() else 'SELECT COUNT(0) AS total FROM ('+base+') page_count'
            count_args=[params[n] for n in re.findall(r'#\{([^}]+)\}',count_sql)] if custom.exists() else args
            count_sql=re.sub(r'#\{[^}]+\}','%s',count_sql)
            cases.append({'name':name+'_count','sql':count_sql,'args':count_args,'kind':'count'})
    cases += [
      {'name':'school_region','sql':"SELECT id FROM school WHERE school_province IN(SELECT "+('CAST(id AS CHAR)' if phase=='after' else 'id')+" FROM province WHERE province_name=%s) ORDER BY id",'args':['江苏'],'kind':'control'},
      {'name':'comment_page','sql':'SELECT * FROM user_comment WHERE major=%s ORDER BY good DESC,id DESC LIMIT 10','args':['计算机'],'kind':'page'},
      {'name':'comment_count','sql':'SELECT COUNT(*) total FROM user_comment WHERE major=%s AND emotion=%s','args':['计算机',1],'kind':'count'},
      {'name':'catalog_filter','sql':'SELECT id,sku,name,money,sold,resource,src,type,category,version FROM goods WHERE active=1 AND type=%s AND category=%s ORDER BY id LIMIT 10','args':['书籍','工学'],'kind':'control'}]
    return cases
def sql_bench(a):
    folder=OUT/a.phase;folder.mkdir(exist_ok=True);c=connect(a.database,True);results=[]
    with c.cursor() as q:
        q.execute("SELECT ENABLED FROM performance_schema.setup_consumers WHERE NAME='events_statements_history'");ps_history=q.fetchone()
        q.execute('SELECT THREAD_ID FROM performance_schema.threads WHERE PROCESSLIST_ID=CONNECTION_ID()');thread=q.fetchone()
        for case in sql_cases(a.phase):
            sql,args=case['sql'],case['args'];q.execute('EXPLAIN '+sql,args);plan=q.fetchall();q.execute('EXPLAIN ANALYZE '+sql,args);analyze=q.fetchall()
            for _ in range(5):q.execute(sql,args);q.fetchall()
            times=[];fingerprints=[];row_counts=[]
            for _ in range(a.repeats):
                start=time.perf_counter_ns();q.execute(sql,args);rows=q.fetchall();times.append((time.perf_counter_ns()-start)/1e6);fingerprints.append(canonical(rows));row_counts.append(len(rows))
            assert len(set(fingerprints))==1,case['name']
            marker='/*sql_perf_'+case['name']+'*/';q.execute(marker+' '+sql,args);q.fetchall();actual=None
            if ps_history and ps_history['ENABLED']=='YES' and thread:
                q.execute("SELECT ROWS_EXAMINED,ROWS_SENT,TIMER_WAIT FROM performance_schema.events_statements_history WHERE THREAD_ID=%s AND SQL_TEXT LIKE %s ORDER BY EVENT_ID DESC LIMIT 1",(thread['THREAD_ID'],marker+'%'));actual=q.fetchone()
            results.append({**case,'plan':plan,'analyze':analyze,'samples_ms':times,'statistics':stats(times),'result_sha256':fingerprints[0],'returned_rows':row_counts[0],'actual_statement':actual,'warmup':5})
    c.close();d={'database':a.database,'phase':a.phase,'repeats':a.repeats,'sql_cache':'MySQL8 has no query cache; warm InnoDB; direct SQL bypasses Redis','results':results};(folder/'sql-results.json').write_text(json.dumps(d,ensure_ascii=False,indent=2,default=str),encoding='utf8')
    print(json.dumps([{'name':r['name'],**r['statistics'],'rows_examined':(r['actual_statement'] or {}).get('ROWS_EXAMINED')} for r in results],ensure_ascii=False))
def http_bench(a):
    # The same endpoints/parameters are used in both artifact phases and both cache modes.
    nav={'score_province':'河北','examMode':'3+1+2','firstSubject':'物理','secondarySubjects':['化学','生物'],'score':600,'dataYear':2025,'school_province':'全部','school_level':'全部','pageNum':1,'pageSize':10,'sort':'scoreAsc'}
    endpoints=[('navigation','/start_select',nav),('schools','/api/catalog/schools',{'pageNum':1,'pageSize':10}),('majors','/api/catalog/majors',{'pageNum':1,'pageSize':10})]
    records=[]
    for name,path,body in endpoints:
        for _ in range(10):
            r=requests.post(a.base_url+path,json=body,timeout=20) if body else requests.get(a.base_url+path,timeout=20);r.raise_for_status()
        expected=canonical(r.json())
        for workers in a.concurrency:
            barrier=threading.Barrier(workers);end=[0.0]
            def run(_):
                session=requests.Session();samples=[];errors=0;bad=0;barrier.wait()
                while time.perf_counter()<end[0]:
                    start=time.perf_counter_ns()
                    try:
                        r=session.post(a.base_url+path,json=body,timeout=20) if body else session.get(a.base_url+path,timeout=20)
                        if r.status_code!=200:errors+=1
                        elif canonical(r.json())!=expected:bad+=1
                    except requests.RequestException:errors+=1
                    samples.append((time.perf_counter_ns()-start)/1e6)
                session.close();return samples,errors,bad
            start=time.perf_counter();end[0]=start+a.duration
            with concurrent.futures.ThreadPoolExecutor(max_workers=workers) as pool:parts=list(pool.map(run,range(workers)))
            elapsed=time.perf_counter()-start;samples=[v for x in parts for v in x[0]];errors=sum(x[1] for x in parts);bad=sum(x[2] for x in parts)
            records.append({'endpoint':name,'path':path,'body':body,'workers':workers,'duration_requested_s':a.duration,'elapsed_s':elapsed,**stats(samples),'qps':len(samples)/elapsed,'http_errors':errors,'wrong_payloads':bad,'error_rate':errors/len(samples),'samples_ms':samples,'expected_response_sha256':expected})
    p=OUT/a.phase/('http-'+a.cache+'.json');p.write_text(json.dumps({'phase':a.phase,'cache':a.cache,'load_model':'closed-loop; Python client/loopback may constrain QPS','results':records},ensure_ascii=False,indent=2),encoding='utf8');print(json.dumps([{k:v for k,v in x.items() if k not in ['samples_ms','body']} for x in records],ensure_ascii=False))
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('--phase',choices=['before','after'],required=True);p.add_argument('--database',default='college_navigation');p.add_argument('--mode',choices=['sql','http'],default='sql');p.add_argument('--repeats',type=int,default=30);p.add_argument('--base-url',default='http://127.0.0.1:18086');p.add_argument('--cache',choices=['off','on'],default='off');p.add_argument('--duration',type=int,default=5);p.add_argument('--concurrency',type=int,nargs='+',default=[10,50]);a=p.parse_args();sql_bench(a) if a.mode=='sql' else http_bench(a)
