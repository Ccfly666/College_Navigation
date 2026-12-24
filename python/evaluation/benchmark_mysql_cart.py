"""Paired read-only benchmark of the old per-ID cart read and new batch read.
Uses existing real cart rows; no orders, stock, users, or fixtures are written.
"""
import json,time,hashlib,statistics,math

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import ROOT,connect
OUT=ROOT/'runtime/output/mysql-performance'
OUT.mkdir(parents=True, exist_ok=True)
def fingerprint(rows):return hashlib.sha256(json.dumps(rows,sort_keys=True,default=str).encode()).hexdigest()
def main():
    case=json.loads((OUT/'cart-case.json').read_text(encoding='utf8'));owner=case['owner'];ids=[r['id'] for r in case['rows']];assert 1<=len(ids)<=50
    c=connect(autocommit=True);samples={'before':[],'after':[]};hashes=set();counts={}
    with c.cursor() as q:
        def read(phase):
            if phase=='before':
                rows=[]
                for id in ids:
                    q.execute('SELECT product_id,quantity FROM shopcar WHERE id=%s AND owner=%s',(id,owner));row=q.fetchone();assert row is not None;rows.append({'id':id,**row})
                return rows
            q.execute('SELECT id,product_id,quantity FROM shopcar WHERE owner=%s AND id IN ('+','.join(['%s']*len(ids))+') ORDER BY id',[owner,*ids]);return q.fetchall()
        for i in range(55):
            for phase in (['before','after'] if i%2 else ['after','before']):
                start=time.perf_counter_ns();rows=read(phase);elapsed=(time.perf_counter_ns()-start)/1e6;hashes.add(fingerprint(rows))
                if i>=5:samples[phase].append(elapsed)
        for phase in samples:
            q.execute("SHOW SESSION STATUS LIKE 'Com_select'");a=int(q.fetchone()['Value']);read(phase);q.execute("SHOW SESSION STATUS LIKE 'Com_select'");counts[phase]=int(q.fetchone()['Value'])-a
    c.close();assert len(hashes)==1
    results={}
    for phase,values in samples.items():
        values=sorted(values);results[phase]={'sql_executions':counts[phase],'n':len(values),'mean_ms':statistics.mean(values),'p50_ms':statistics.median(values),'p95_ms':values[math.ceil(.95*len(values))-1],'samples_ms':values}
    assert counts=={'before':len(ids),'after':1}
    d={'database':'college_navigation','real_existing_cart_rows':len(ids),'pairing':'alternating AB/BA, 5 warm-up rounds, 50 recorded rounds; same connection/schema/data','writes':False,'equal_result_sha256':next(iter(hashes)),'results':results};(OUT/'cart-results.json').write_text(json.dumps(d,indent=2),encoding='utf8');print(json.dumps({k:{x:y for x,y in v.items() if x!='samples_ms'} for k,v in results.items()}))
if __name__=='__main__':main()
