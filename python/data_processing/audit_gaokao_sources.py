"""Classify coverage gaps against the downloaded validated source pool, without more downloads."""
import collections,csv,json,re
from clean_gaokao import norm,integer,digest

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import DATA,ROOT,COMBINATIONS,subject_mask

def main():
    schools={norm(s['name']) for s in map(json.loads,(DATA/'raw/universities.jsonl').read_text(encoding='utf-8').splitlines()) if s['level'] in ['本科','专科'] and s['code']}
    provinces=json.loads((ROOT/'src/main/resources/static/data/volunteer-312-policy.json').read_text(encoding='utf-8'))['firstExamYears']
    conflicts=set()
    for line in (DATA/'quarantine.jsonl').open(encoding='utf-8'):
        issue=json.loads(line)
        if issue['reason']=='conflicting_scores_or_ranks':conflicts.add(issue['data']['business_key'])
    counts=collections.Counter();seen=set()
    for path in (DATA/'raw').glob('*-major.csv'):
        with path.open(encoding='utf-8-sig',newline='') as stream:
            for row in csv.DictReader(stream):
                r={k:(v or '').strip() for k,v in row.items()};r['province']={'内蒙':'内蒙古'}.get(r['province'],r['province'])
                if r['year'] not in ['2025','2026'] or r['province'] not in provinces or r['category'] not in ['物理类','历史类'] or norm(r['university_name']) not in schools:continue
                if not r['major_name'] or not r['batch'] or any(x in r['batch'] for x in ['艺术','体育','春季','对口','单招']):continue
                mask=subject_mask(r['subject_req'],r['category'])
                if not mask:continue
                try:
                    score=integer(r['min_score'],False);rank=integer(r['min_rank']);maximum=integer(r['max_score'])
                    if not 100<=score<=750 or rank is not None and rank<=0 or maximum is not None and maximum<score:continue
                except ValueError:continue
                key=digest({'school_name':r['university_name'],'major_name':r['major_name'],'major_note':r['major_note'],'province':r['province'],'year':int(r['year']),'track':'PHYSICS' if r['category']=='物理类' else 'HISTORY','batch':r['batch'],'major_group':r['major_group'],'admission_school_code':r['university_code'],'admission_major_code':r['major_code'],'subject_requirement':r['subject_req']})
                if key in conflicts or key in seen:continue
                seen.add(key);counts[(r['province'],int(r['year']),mask,score)]+=1
    pool=[]
    for province in provinces:
        for year in [2025,2026]:
            province_rows=sum(n for (p,y,m,s),n in counts.items() if p==province and y==year)
            for option,c in enumerate(COMBINATIONS,1):
                eligible=[(s,n) for (p,y,m,s),n in counts.items() if p==province and y==year and m&(1<<(option-1))]
                for score in [400,450,500,550,600,650]:pool.append({'province':province,'year':year,'combination':c,'score':score,'source_count':sum(n for s,n in eligible if s<score+20),'province_source_rows':province_rows})
    report={'validated_source_rows':sum(counts.values()),'coverage':pool,'source_basis':'Downloaded ordinary subject-level admissions with known official school name, valid 2025/2026 score and explicit subject rule; conflicting business keys quarantined; no extra download.'}
    (ROOT/'runtime/output/gaokao-source-pool.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
    print('Validated source pool:',report['validated_source_rows'])

if __name__=='__main__':main()
