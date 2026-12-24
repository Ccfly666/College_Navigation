"""Read-only final integrity/build evidence for the SQL performance task."""
import csv,hashlib,json,zipfile,xml.etree.ElementTree as ET

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import ROOT,connect

def main():
    out=ROOT/'runtime/output/mysql-performance'
    before=json.loads((out/'audit-before.json').read_text(encoding='utf8'))
    c=connect('college_navigation',True);tables={};changes=[]
    with c.cursor() as q:
        for name,old in before['tables'].items():
            if old['type']!='BASE TABLE':continue
            escaped='`'+name.replace('`','``')+'`'
            q.execute('SELECT COUNT(*) n FROM '+escaped);n=q.fetchone()['n']
            q.execute('CHECKSUM TABLE '+escaped);checksum=q.fetchone()['Checksum']
            q.execute('SHOW INDEX FROM '+escaped);indexes=q.fetchall()
            tables[name]={'rows':n,'checksum':checksum,'indexes':indexes}
            if n!=old['rows'] or checksum!=old['checksum']:changes.append(name)
    c.close()
    sql=[];http=[]
    for file,kind,key in [('sql-results.json',sql,'name'),('http-off.json',http,'endpoint')]:
        a=json.loads((out/'before'/file).read_text(encoding='utf8'))['results'];b=json.loads((out/'after'/file).read_text(encoding='utf8'))['results']
        for x,y in zip(a,b):
            field='result_sha256' if kind is sql else 'expected_response_sha256'
            assert x[key]==y[key] and x[field]==y[field]
            kind.append({'case':x[key],'workers':x.get('workers'),'equal':True})
    suites=[]
    for f in sorted((ROOT/'target/surefire-reports').glob('TEST-*.xml')):
        r=ET.parse(f).getroot();suites.append({k:r.attrib.get(k) for k in ['name','tests','failures','errors','skipped']})
    totals={k:sum(int(s[k] or 0) for s in suites) for k in ['tests','failures','errors','skipped']}
    jar=ROOT/'runtime/College_Navigation.jar'
    with zipfile.ZipFile(jar) as z:libs=[i.filename for i in z.infolist() if i.filename.startswith('BOOT-INF/lib/') and i.filename.endswith('.jar')]
    pools={}
    for phase in ['before','after']:
        with (out/phase/'pool-off.csv').open() as f:rows=list(csv.DictReader(f))
        pools[phase]={key:max(int(r[key]) for r in rows) for key in ['active','idle','total','awaiting']}
    evidence={'main_database':'college_navigation','tables':tables,'changed_data_tables':changes,'base_table_count':len(tables),'data_unchanged':not changes,'sql_result_comparisons':sql,'http_result_comparisons':http,'test_totals':totals,'test_suites':suites,'pool_peaks':pools,'jar':{'path':str(jar),'bytes':jar.stat().st_size,'sha256':hashlib.sha256(jar.read_bytes()).hexdigest(),'runtime_libraries':len(libs)}}
    (out/'audit-after.json').write_text(json.dumps(evidence,ensure_ascii=False,indent=2,default=str),encoding='utf8')
    print(json.dumps({k:v for k,v in evidence.items() if k not in ['tables','test_suites']},ensure_ascii=False,indent=2))
    assert not changes and not totals['failures'] and not totals['errors']

if __name__=='__main__':main()
