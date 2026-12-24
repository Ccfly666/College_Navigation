"""Validate, quarantine, deterministically stratify and build a linked small dataset.
No synthesized scores, ranks, departments, national major codes or subject rules.
"""
from collections import Counter, defaultdict, deque
import csv, hashlib, json, re, unicodedata

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import DATA, ROOT, subject_mask, COMBINATIONS

def norm(value):
    return unicodedata.normalize('NFKC', value or '').strip()

def digest(value):
    return hashlib.sha256(json.dumps(value,ensure_ascii=False,sort_keys=True,separators=(',',':')).encode()).hexdigest()

def integer(value, nullable=True):
    if value in ['',None]:
        if nullable:return None
        raise ValueError('missing_number')
    if not re.fullmatch(r'\d+(?:\.0+)?',str(value)):raise ValueError('noninteger_number')
    return int(float(value))

def main():
    sources=json.loads((DATA/'sources.json').read_text(encoding='utf-8'))
    official=json.loads((DATA/'official-2026-sources.json').read_text(encoding='utf-8'))
    school_catalog={norm(s['name']):s for s in map(json.loads,(DATA/'raw/universities.jsonl').read_text(encoding='utf-8').splitlines()) if s['level'] in ['本科','专科'] and s['code']}
    policy=json.loads((ROOT/'src/main/resources/static/data/volunteer-312-policy.json').read_text(encoding='utf-8'))
    rows=[]; rejected=Counter(); rules=Counter(); all_count=0; duplicate=0
    quarantine=DATA/'quarantine.jsonl'
    with quarantine.open('w',encoding='utf-8') as bad:
        for f in sorted((DATA/'raw').glob('*-major.csv')):
            file_source=next((e['url'] for e in sources['files'] if f.name.startswith(e['path'].split('/')[2]+'-')),None)
            with f.open(encoding='utf-8-sig',newline='') as stream:
                for line,original in enumerate(csv.DictReader(stream),2):
                    all_count+=1;r={k:(v or '').strip() for k,v in original.items()}
                    # This source uses 内蒙 in the neimenggu CSV; province table uses 内蒙古.
                    r['province']={'内蒙':'内蒙古'}.get(r['province'],r['province'])
                    try:
                        if r['year'] not in ['2025','2026']:raise ValueError('wrong_year')
                        if r['province'] not in policy['firstExamYears']:raise ValueError('unsupported_province')
                        if r['category'] not in ['物理类','历史类']:raise ValueError('not_ordinary_312_track')
                        if any(x in r['batch'] for x in ['艺术','体育','春季','对口','单招']):raise ValueError('nonordinary_batch')
                        if not r['major_name'] or not r['batch']:raise ValueError('missing_major_or_batch')
                        if '专业组' in r['major_name'] and not re.search('[学工程技术]',r['major_name']):raise ValueError('group_score_not_major')
                        school=school_catalog.get(norm(r['university_name']))
                        if not school:raise ValueError('school_name_requires_verification')
                        mask=subject_mask(r['subject_req'],r['category']);rules[r['category']+' | '+r['subject_req']]+=1
                        if not mask:raise ValueError('unknown_or_impossible_subject_rule')
                        score=integer(r['min_score'],False);rank=integer(r['min_rank'])
                        if not 100<=score<=750 or rank is not None and rank<=0:raise ValueError('invalid_score_or_rank')
                        maximum=integer(r['max_score'])
                        if maximum is not None and maximum<score:raise ValueError('max_below_min')
                        school_level=school['level'];ownership=school['ownership']
                        source=r.get('source_url') or file_source
                        if not source:raise ValueError('unknown_source')
                        record={'school_name':school['name'],'major_name':r['major_name'],'major_note':r['major_note'],
                            'province':r['province'],'year':int(r['year']),'track':'PHYSICS' if r['category']=='物理类' else 'HISTORY',
                            'batch':r['batch'],'major_group':r['major_group'],'admission_school_code':r['university_code'],
                            'admission_major_code':r['major_code'],'subject_requirement':r['subject_req'],'subject_mask':mask,
                            'min_score':score,'min_rank':rank,'source_url':source,'source_file':f.name,
                            'source_row':integer(r.get('source_line')) or line,'source_sha256':next((e['sha256'] for e in official['files'] if e['url']==source),None) if r['year']=='2026' else next(e['sha256'] for e in sources['files'] if e['url']==source)}
                        # Local admission-identity preserves all source distinctions; external codes remain scoped.
                        record['business_key']=digest({k:record[k] for k in ['school_name','major_name','major_note','province','year','track','batch','major_group','admission_school_code','admission_major_code','subject_requirement']})
                        record['record_key']=digest({**{k:v for k,v in record.items() if not k.startswith('source')},'min_score':score,'min_rank':rank})
                        record['_tier']=('985' if school['is985'] else '211' if school['is211'] else '双一流' if school['isDoubleFirstClass'] else ownership+school_level)
                        rows.append(record)
                    except (ValueError,KeyError) as exc:
                        reason=str(exc);rejected[reason]+=1
                        bad.write(json.dumps({'reason':reason,'file':f.name,'row':line,'data':original},ensure_ascii=False)+'\n')
        grouped=defaultdict(list)
        for row in rows:grouped[row['business_key']].append(row)
        valid=[]
        for group in grouped.values():
            values={(r['min_score'],r['min_rank']) for r in group}
            if len(values)>1:
                rejected['conflicting_scores_or_ranks']+=len(group)
                for row in group:bad.write(json.dumps({'reason':'conflicting_scores_or_ranks','data':row},ensure_ascii=False)+'\n')
            else:
                duplicate+=len(group)-1;valid.append(group[0])
    # Greedy school coverage, weighted toward rare province/track/band/tier cells.
    cells=defaultdict(set);frequency=Counter();school_sizes=Counter()
    for r in valid:
        cell=(r['province'],r['track'],r['min_score']//50,r['_tier'])
        cells[r['school_name']].add(cell);frequency[cell]+=1;school_sizes[r['school_name']]+=1
    selected={'厦门大学嘉庚学院'} & set(cells);covered=set().union(*(cells[s] for s in selected))
    weights={cell:1/(n**.5) for cell,n in frequency.items()}
    members=defaultdict(set)
    for school,school_cells in cells.items():
        for cell in school_cells:members[cell].add(school)
    gains={s:sum(weights[c] for c in cells[s]-covered) for s in cells if s not in selected}
    while len(selected)<min(500,len(cells)):
        winner=max(gains,key=lambda s:(round(gains[s],10),len(cells[s]),school_sizes[s],s))
        selected.add(winner);del gains[winner]
        for cell in cells[winner]-covered:
            for school in members[cell]:
                if school in gains:gains[school]-=weights[cell]
        covered.update(cells[winner])
    eligible=[r for r in valid if r['school_name'] in selected]
    buckets=defaultdict(list)
    for r in eligible:
        buckets[(r['year'],r['province'],r['track'],r['min_score']//50,r['_tier'],r['subject_mask'])].append(r)
    pools=[]
    for key,bucket in sorted(buckets.items()):
        schools=defaultdict(list)
        for row in sorted(bucket,key=lambda r:(r['school_name'],r['major_name'],r['min_score'],r['record_key'])):schools[row['school_name']].append(row)
        # Rotate through schools within every stratum, then through strata.
        queue=deque(deque(s) for s in schools.values());ordered=[]
        while queue:
            group=queue.popleft();ordered.append(group.popleft())
            if group:queue.append(group)
        pools.append(deque(ordered))
    # Retain every valid small 2026 supplement before distributing the 2025 budget.
    picked=[r for r in eligible if r['year']==2026]
    pools=[deque(r for r in pool if r['year']!=2026) for pool in pools]
    queue=deque(pool for pool in pools if pool)
    while queue and len(picked)<30000:
        pool=queue.popleft();picked.append(pool.popleft())
        if pool:queue.append(pool)
    picked.sort(key=lambda r:(r['year'],r['province'],r['track'],r['min_score'],r['record_key']))
    schools=[school_catalog[norm(name)] for name in sorted({r['school_name'] for r in picked})]
    for r in picked:del r['_tier']
    result={'version':'gaokao-20261210-v1','schools':schools,'records':picked,'notes':{'departments':None,'standard_major_codes':None,'school_metadata_snapshot':'2026-06-17; not historical 2025 classification'}}
    (DATA/'dataset.json').write_text(json.dumps(result,ensure_ascii=False,separators=(',',':')),encoding='utf-8')
    report={'input_rows':all_count,'accepted_before_sampling':len(valid),'selected':len(picked),'schools':len(schools),'duplicates_removed':duplicate,
        'quarantined':dict(rejected),'years':dict(Counter(r['year'] for r in picked)),
        'province_track':dict(Counter(f"{r['province']} | {r['year']} | {r['track']}" for r in picked)),
        'score_bands':dict(Counter(f"{r['province']} | {r['track']} | {r['min_score']//50*50}-{r['min_score']//50*50+49}" for r in picked)),
        'combinations':{c:sum(bool(r['subject_mask']&(1<<i)) for r in picked) for i,c in enumerate(COMBINATIONS)},
        'rules':{key:{'count':n,'mask':subject_mask(key.split(' | ',1)[1],key.split(' | ',1)[0])} for key,n in sorted(rules.items())},
        'selection':'Greedy coverage of province/track/50-point band/school tier, capped at 500 schools; round-robin over year/province/track/band/tier/subject-rule strata and schools; max 30000; no random or first-N sample.',
        'files':{f.name:f.stat().st_size for f in DATA.iterdir() if f.is_file()}}
    (ROOT/'runtime/output/gaokao-cleaning.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps({k:report[k] for k in ['input_rows','accepted_before_sampling','selected','schools','duplicates_removed','quarantined','years']},ensure_ascii=True))

if __name__=='__main__':main()
