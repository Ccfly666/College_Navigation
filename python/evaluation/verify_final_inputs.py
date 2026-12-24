"""Read-only malformed input/normal empty-result HTTP checks on the final JAR."""
import argparse,json,urllib.request,urllib.error

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import ROOT

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--base-url',default='http://127.0.0.1:18086');a=p.parse_args()
    base={'score_province':'河北','examMode':'3+1+2','firstSubject':'物理','secondarySubjects':['化学','生物'],'score':600,'dataYear':2025,'school_province':'全部','school_level':'全部','pageNum':1,'pageSize':10,'sort':'scoreAsc'}
    def request(body):
        req=urllib.request.Request(a.base_url+'/start_select',data=json.dumps(body).encode(),headers={'Content-Type':'application/json'})
        try:
            with urllib.request.urlopen(req,timeout=15) as r:return r.status,json.load(r)
        except urllib.error.HTTPError as e:return e.code,json.load(e)
    cases=[('duplicate_secondary',{'secondarySubjects':['化学','化学']}),('foreign_secondary',{'secondarySubjects':['化学','物理']}),('old_first_track',{'firstSubject':'理科'}),('missing_secondary',{'secondarySubjects':[]}),('unsupported_province',{'score_province':'北京'}),('wrong_mode',{'examMode':'3+3'}),('future_year',{'dataYear':2027}),('before_reform',{'score_province':'山西','dataYear':2024}),('negative_score',{'score':-1}),('missing_province',{'score_province':None}),('empty_province',{'score_province':''}),('unknown_level',{'school_level':'不存在的层次'})]
    results=[]
    for name,changes in cases:
        status,_=request({**base,**changes});assert status==400,(name,status);results.append({'case':name,'status':status})
    status,data=request({**base,'score_province':'山西','score':400});assert status==200 and data['code']==1 and data['data']['total']==0
    status,unmatched=request({**base,'school_province':'不存在的地区'});assert status==200 and unmatched['code']==1 and unmatched['data']['total']==0
    _,normal=request(base);status,untrusted=request({**base,'sort':'min_score; DROP TABLE school'});assert status==200 and untrusted==normal
    status,page=request({**base,'pageNum':0,'pageSize':100000});assert status==200 and page['data']['pageNum']==1 and page['data']['pageSize']==100
    report={'passed':True,'invalid_cases':results,'legal_empty_result':{'http':200,'total':0},'unmatched_region_returns_empty_not_error':True,'unknown_sort_safely_uses_fixed_ascending_sql':True,'pagination_clamped_to_1_through_100':True,'writes':False}
    (ROOT/'runtime/output/final-input-validation.json').write_text(json.dumps(report,indent=2),encoding='utf8');print(json.dumps(report))

if __name__=='__main__':main()
