"""Repair only verified current-navigation school province errors, preserving admissions."""
import argparse,json

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import ROOT,connect
from supplement_common import CATALOG,norm

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--database',required=True);p.add_argument('--apply',action='store_true');a=p.parse_args()
    if a.database not in ['college_navigation','college_navigation_gaokao_stage']:raise ValueError('Unsupported audited database')
    directory=json.loads((ROOT/'data/gaokao/supplements/2026/gaokao-schools.json').read_text(encoding='utf8'))['data']
    external={}
    for value in directory.values():external.setdefault(norm(value['name']),[]).append(value)
    c=connect(a.database);changes=[]
    with c.cursor() as q:
        q.execute('CHECKSUM TABLE school_to_province_score,major_range,gaokao_admission');before=q.fetchall()
        q.execute('SELECT id,province_name FROM province');provinces={r['province_name']:r['id'] for r in q.fetchall()}
        q.execute('SELECT DISTINCT s.id,s.school_name,s.school_province,sp.national_school_code FROM school s JOIN gaokao_admission a ON a.school_id=s.id JOIN gaokao_school_profile sp ON sp.school_id=s.id')
        for row in q.fetchall():
            official=CATALOG[norm(row['school_name'])]
            assert str(official['code'])==str(row['national_school_code'])
            province=next(p for p in provinces if official['province'].startswith(p))
            if str(row['school_province'])==str(provinces[province]):continue
            matches=external.get(norm(row['school_name']),[])
            if len(matches)!=1 or matches[0]['p']!=province:raise ValueError('Sources disagree on '+row['school_name'])
            changes.append({**row,'correct_province':province,'correct_province_id':provinces[province]})
        if a.apply:
            for row in changes:q.execute('UPDATE school SET school_province=%s WHERE id=%s AND school_province=%s',(row['correct_province_id'],row['id'],row['school_province']))
        q.execute('CHECKSUM TABLE school_to_province_score,major_range,gaokao_admission');assert q.fetchall()==before
        c.commit()
    report={'database':a.database,'applied':a.apply,'changes':changes,'admissions_checksums_unchanged':True,'sources':'Existing MOE universities.jsonl school name/code/province and gaokao public school directory exact name/province must agree.'}
    (ROOT/'runtime/output'/('final-province-repair-'+a.database+'.json')).write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf8');print(json.dumps({'database':a.database,'applied':a.apply,'changed':len(changes)}));c.close()

if __name__=='__main__':main()
