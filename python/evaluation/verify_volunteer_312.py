"""Read-only MySQL / HTTP verification of the 3+1+2 volunteer query.
Requires the app on --base-url and an isolated Redis on 6389. No fixtures, DDL or data writes.
"""

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import configuration
from pathlib import Path
import argparse,re,subprocess,os,json,urllib.request,urllib.error
R=Path(__file__).resolve().parents[2];parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--base-url',default='http://127.0.0.1:18086');args=parser.parse_args()
policy=json.loads((R/'src/main/resources/static/data/volunteer-312-policy.json').read_text(encoding='utf-8'))
props=configuration();env=os.environ.copy();env['MYSQL_PWD']=props['spring.datasource.password']
def sql(query):
 result=subprocess.run(['mysql','--default-character-set=utf8mb4','-u',props['spring.datasource.username'],'-D','college_navigation','-N','-B'],input=query.encode('utf-8'),env=env,capture_output=True,check=True)
 return result.stdout.decode('utf-8').strip().splitlines()
def call(query):
 request=urllib.request.Request(args.base_url+'/start_select',data=json.dumps(query).encode(),headers={'Content-Type':'application/json'})
 try:
  with urllib.request.urlopen(request,timeout=20) as r:return r.status,json.load(r)
 except urllib.error.HTTPError as e:return e.code,json.load(e)
def query(option,province='河北'):
 subjects=[['物理','化学','生物'],['物理','化学','政治'],['物理','化学','地理'],['物理','生物','政治'],['物理','生物','地理'],['物理','地理','政治'],['历史','化学','地理'],['历史','化学','生物'],['历史','化学','政治'],['历史','生物','政治'],['历史','生物','地理'],['历史','地理','政治']][option-1]
 return {'score_province':province,'examMode':'3+1+2','firstSubject':subjects[0],'secondarySubjects':subjects[1:],'score':900,'school_province':'全部','school_level':'全部','pageNum':1,'pageSize':5,'sort':'scoreAsc'}
def reference(option,province='河北',descending=False):
 name=province.encode().hex();year=policy['firstExamYears'][province];track='PHYSICS' if option<=6 else 'HISTORY';direction='DESC' if descending else 'ASC'
 return [int(x) for x in sql("SELECT r.id FROM school_to_province_score r JOIN school s ON s.id=r.school_id JOIN major m ON m.id=r.major_id JOIN province p ON p.id=r.province_id WHERE p.province_name=CONVERT(UNHEX('"+name+"') USING utf8mb4) AND r.data_year>="+str(year)+" AND r.admission_track='"+track+"' AND r.min_score<920 AND EXISTS(SELECT 1 FROM major_range mr WHERE mr.id=r.major_id AND mr.option"+str(option)+"=1) ORDER BY r.min_score "+direction+",r.id "+direction)]
def check(option,province='河北'):
 q=query(option,province);status,result=call(q);assert status==200 and result['code']==1;page=result['data'];expected=reference(option,province)
 assert page['total']==len(expected);assert [r['admission_id'] for r in page['records']]==expected[:5]
 for row in page['records']:
  assert row['data_year']>=policy['firstExamYears'][province];assert row['admission_track']==('PHYSICS' if option<=6 else 'HISTORY')
  assert row['min_score']==(row['since_minscore'] if option<=6 else row['literature_minscore'])
 return {'province':province,'option':option,'total':page['total']}
report={'date':'2026-12-09','database':'college_navigation','read_only_business_data':True,'combinations':[check(i) for i in range(1,13)]}
# The database contains actual pre-reform 2020 records for Hunan; none may enter the current query.
report['hunan_tracks']=[check(1,'湖南'),check(12,'湖南')]
for province in ['贵州','河南','安徽','四川']:
 for option in [1,12]:assert check(option,province)['total']==0
report['new_reform_provinces_have_no_eligible_records']=True
for province in ['北京','天津','上海','浙江','山东','海南','西藏','新疆']:assert call(query(1,province))[0]==400
invalid=query(1);invalid['secondarySubjects']=['化学','化学'];assert call(invalid)[0]==400
invalid=query(1);invalid['examMode']='文理分科';assert call(invalid)[0]==400
for province in ['河北','湖南','福建','重庆']:
 expected=reference(1,province)
 if len(expected)>5:
  q=query(1,province);q['pageNum']=2;page=call(q)[1]['data'];assert [r['admission_id'] for r in page['records']]==expected[5:10]
  q['pageNum']=1;q['sort']='scoreDesc';page=call(q)[1]['data'];assert [r['admission_id'] for r in page['records']]==reference(1,province,True)[:5]
  q['sort']='scoreAsc';q['pageNum']=999;page=call(q)[1]['data'];last=(len(expected)-1)//5*5;assert [r['admission_id'] for r in page['records']]==expected[last:];report['paging_sort_province']=province;break
assert 'paging_sort_province' in report
cli=str(ROOT/'runtime/redis/redis-cli.exe')
def redis_info():
 raw=subprocess.run([cli,'-p','6389','INFO','stats'],capture_output=True,check=True).stdout.decode()
 return int(next(line.split(':',1)[1].strip() for line in raw.splitlines() if line.startswith('keyspace_hits:')))
q=query(1);q['pageSize']=7;first=call(q)[1];before=redis_info();second=call(q)[1];after=redis_info();assert first==second and after>before;report['redis_cache_hit_delta']=after-before
with urllib.request.urlopen(args.base_url+'/oldtestscore') as r:assert json.load(r);report['historical_statistics_available']=r.status==200
with urllib.request.urlopen(args.base_url+'/data/volunteer-312-policy.json') as r:assert json.load(r)['version']==policy['version'];report['packaged_policy_available']=True
integrity=json.loads((R/'runtime/output/volunteer-312-database-integrity.json').read_text(encoding='utf-8'));integrity['after']=sql('CHECKSUM TABLE school_to_province_score,major_range; SELECT COUNT(*) FROM school_to_province_score;');assert [x.strip() for x in integrity['before']]==integrity['after'];integrity['unchanged']=True;(R/'runtime/output/volunteer-312-database-integrity.json').write_text(json.dumps(integrity,indent=2),encoding='utf-8')
report['historical_tables_unchanged']=True;report['passed']=True
(R/'runtime/output/volunteer-312-live-verification.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8');print(json.dumps({'passed':True,'twelve_combinations':True,'redis_cache_hit_delta':report['redis_cache_hit_delta'],'historical_tables_unchanged':True},ensure_ascii=True))
