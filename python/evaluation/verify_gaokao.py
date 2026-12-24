"""Read-only linked-data/HTTP coverage acceptance against real MySQL.
python scripts/verify_gaokao.py --database college_navigation --base-url http://127.0.0.1:18086
No fixtures, fake admissions, user creation or unrelated business writes.
"""
import argparse,collections,json,math,urllib.request,urllib.error

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import ROOT,DATA,COMBINATIONS,connect,subject_mask

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--database',default='college_navigation');p.add_argument('--base-url',default='http://127.0.0.1:18086');a=p.parse_args()
    connection=connect(a.database);policy=json.loads((ROOT/'src/main/resources/static/data/volunteer-312-policy.json').read_text(encoding='utf-8'))
    dataset=json.loads((DATA/'dataset.json').read_text(encoding='utf-8'))
    for path in sorted((DATA/'supplements').glob('*/dataset.json')):
        supplement=json.loads(path.read_text(encoding='utf-8'))
        with connection.cursor() as q:
            q.execute('SELECT COUNT(*) AS n FROM gaokao_admission WHERE dataset_version=%s',(supplement['version'],))
            if q.fetchone()['n']:dataset['records'].extend(supplement['records'])
    source_pool=json.loads((ROOT/'runtime/output/gaokao-source-pool.json').read_text(encoding='utf-8'))
    source_coverage={(r['province'],r['year'],r['combination'],r['score']):r for r in source_pool['coverage']}
    with connection.cursor() as q:
        q.execute('SELECT r.*,p.province_name,s.school_name,s.school_icon,s.school_province,sp.education_level,sp.ownership,sp.is_985,sp.is_211,sp.is_double_first_class,sm.admission_name,sm.notes FROM gaokao_admission r JOIN province p ON p.id=r.province_id JOIN school s ON s.id=r.school_id JOIN school_major sm ON sm.id=r.school_major_id AND sm.school_id=r.school_id AND sm.major_id=r.major_id JOIN gaokao_school_profile sp ON sp.school_id=r.school_id')
        rows=q.fetchall();q.execute('SELECT COUNT(*) AS n FROM gaokao_admission');assert q.fetchone()['n']==len(rows)==len(dataset['records'])
        q.execute('SELECT id,province_name FROM province');province_ids={r['province_name']:r['id'] for r in q.fetchall()}
    known={r['record_key']:r for r in dataset['records']}
    for r in rows:
        original=known[r['record_key']]
        for actual,field in [('min_score','min_score'),('min_rank','min_rank'),('data_year','year'),('admission_name','major_name'),('subject_requirement','subject_requirement'),('subject_mask','subject_mask'),('source_sha256','source_sha256')]:assert r[actual]==original[field],(r['id'],field)
        assert r['subject_mask']==subject_mask(r['subject_requirement'],'物理类' if r['admission_track']=='PHYSICS' else '历史类')
        assert (ROOT/'src/main/resources/static/CN_Web/img/school_icon'/r['school_icon']).is_file() or (ROOT/'src/main/resources/static/CN_Web/img/school_icon/placeholder.svg').is_file()
    coverage=[];api_checks=[];zeros=[]
    by_province=collections.defaultdict(list)
    for r in rows:by_province[(r['province_name'],r['data_year'])].append(r)
    def request(province,year,option,score=650,**extra):
        c=COMBINATIONS[option-1];names={'物':'物理','历':'历史','化':'化学','生':'生物','政':'政治','地':'地理'}
        body={'examMode':'3+1+2','score_province':province,'dataYear':year,'firstSubject':names[c[0]],'secondarySubjects':[names[c[1]],names[c[2]]],'score':score,'school_province':'全部','school_level':'全部','sort':'scoreDesc','pageNum':1,'pageSize':10,**extra}
        req=urllib.request.Request(a.base_url+'/start_select',data=json.dumps(body).encode(),headers={'Content-Type':'application/json'})
        with urllib.request.urlopen(req,timeout=30) as f:response=json.load(f)
        assert response['code']==1,response
        return response['data']
    def expected(province,year,option,score=650,level='全部',region='全部',sort='scoreDesc'):
        items=[r for r in by_province[(province,year)] if r['subject_mask']&(1<<(option-1)) and r['min_score']<score+20]
        if region!='全部':items=[r for r in items if str(r['school_province'])==str(province_ids[region])]
        if level=='985':items=[r for r in items if r['is_985']]
        elif level=='211':items=[r for r in items if r['is_211']]
        elif level=='11':items=[r for r in items if r['is_double_first_class']]
        elif level=='公办本科':items=[r for r in items if r['education_level']=='本科' and r['ownership']=='公办']
        elif level=='民办本科':items=[r for r in items if r['education_level']=='本科' and r['ownership']=='民办']
        elif level=='专科':items=[r for r in items if r['education_level']=='专科']
        return sorted(items,key=lambda r:(r['min_score'],r['id']),reverse=sort=='scoreDesc')
    def check(province,year,option,score=650,**filters):
        exp=expected(province,year,option,score,filters.get('school_level','全部'),filters.get('school_province','全部'),filters.get('sort','scoreDesc'))
        got=request(province,year,option,score,**filters);size=filters.get('pageSize',10);page=filters.get('pageNum',1)
        page=min(page,max(1,math.ceil(len(exp)/size)));start=(page-1)*size
        assert got['total']==len(exp),(province,year,option,got['total'],len(exp))
        assert [int(r['admission_id']) for r in got['records']]==[1000000000+r['id'] for r in exp[start:start+size]],(province,year,option,filters)
        for displayed,actual in zip(got['records'],exp[start:start+size]):
            for field in ['school_name','school_icon','data_year','admission_track','min_score','min_rank','batch','major_group','subject_requirement','source_url']:
                assert displayed.get(field)==actual.get(field),(province,year,actual['id'],field)
            assert displayed['major_name']==actual['admission_name']
        api_checks.append({'province':province,'year':year,'option':option,'score':score,'filters':filters,'total':got['total']})
        return got
    for province in policy['firstExamYears']:
        for year in [2025,2026]:
            for option,c in enumerate(COMBINATIONS,1):
                for score in [400,450,500,550,600,650]:
                    exp=expected(province,year,option,score)
                    item={'province':province,'year':year,'combination':c,'score':score,'count':len(exp),'schools':len({r['school_id'] for r in exp}),'majors':len({r['major_id'] for r in exp})};coverage.append(item)
                    available=dict(source_coverage[(province,year,c,score)])
                    added=[r for r in dataset['records'] if r.get('raw_subject_requirement') is not None and r['province']==province and r['year']==year]
                    available['province_source_rows']+=len(added)
                    available['source_count']+=sum(bool(r['subject_mask']&(1<<(option-1))) and r['min_score']<score+20 for r in added)
                    item['source_count']=available['source_count']
                    if not exp:zeros.append({**item,'reason':'data_source_gap' if not available['province_source_rows'] else 'sampling_gap' if available['source_count']>0 else 'real_conditions_do_not_match_in_available_data'})
                check(province,year,option)
    # Score-boundary semantics, year-specific rows, actual filters, stable paging and ordering.
    for province in ['贵州','四川','广东','河南','河北','重庆','湖南','湖北','江苏','安徽']:
        for year in [2025,2026]:
            for score in [400,450,500,550,600,650]:
                for option in [1,12]:check(province,year,option,score)
    for level in ['985','211','11','公办本科','民办本科','专科']:
        check('贵州',2025,1,school_level=level)
    for region in ['北京','上海','湖北','广东','四川']:check('贵州',2025,1,school_province=region)
    check('贵州',2025,1,pageNum=2);check('贵州',2025,1,pageNum=99999);check('贵州',2025,1,sort='scoreAsc')
    for province in ['吉林','江西','重庆','山西','青海']:
        for year in [2025,2026]:
            for level in ['985','211','11','公办本科','民办本科','专科']:check(province,year,1,school_level=level)
            for region in ['北京','江苏','四川','吉林','黑龙江']:check(province,year,1,school_province=region)
            check(province,year,1,pageNum=2)
            check(province,year,1,sort='scoreAsc')
    report={'passed':True,'database':a.database,'records':len(rows),'orphan_rows':0,'record_rules_verified':len(rows),'dataset_values_equal_database':True,
        'years':dict(collections.Counter(r['data_year'] for r in rows)), 'province_count':len({r['province_name'] for r in rows}),
        'http_cases':len(api_checks),'coverage_cases':len(coverage),'cases_at_least_5':sum(r['count']>=5 for r in coverage),
        'empty_cases':len(zeros),'empty_reasons':dict(collections.Counter(r['reason'] for r in zeros)),
        'limitation':'Coverage reflects selected public records, not a complete national admissions census. Source-versus-sampling gaps are compared with the validated downloaded pool in gaokao-source-pool.json; no mismatched API/SQL or orphan records are accepted.',
        'coverage':coverage,'http':api_checks,'empty':zeros}
    (ROOT/'runtime/output'/('gaokao-coverage-'+a.database+'.json')).write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps({k:v for k,v in report.items() if k not in ['coverage','http','empty']},ensure_ascii=True));connection.close()

if __name__=='__main__':main()
