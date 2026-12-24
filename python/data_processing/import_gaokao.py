"""Explicit, idempotent MySQL import. Per user instruction no new backups are made.
python scripts/import_gaokao.py --database college_navigation_gaokao_stage --prepare-stage --apply
python scripts/import_gaokao.py --database college_navigation --apply
Stop app writers first. DDL auto-commits; original historical admissions are untouched.
"""
import argparse, hashlib, json, re
from collections import defaultdict
from clean_gaokao import norm,digest

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import ROOT, DATA, connect

def prepare_stage(name):
    if name=='college_navigation' or not name.startswith('college_navigation_gaokao_stage'):
        raise ValueError('Stage name must start college_navigation_gaokao_stage')
    source=connect(autocommit=True)
    with source.cursor() as q:
        q.execute(f'CREATE DATABASE IF NOT EXISTS `{name}` CHARACTER SET utf8mb4')
    stage=connect(name)
    with source.cursor() as src,stage.cursor() as dst:
        dst.execute('SHOW TABLES')
        if dst.fetchall():raise ValueError('Stage database already populated; refusing to overwrite')
        for table in ['province','school','major','major_range','school_to_province_score']:
            src.execute(f'SHOW CREATE TABLE {table}');definition=src.fetchone()['Create Table'];dst.execute(definition)
            src.execute(f'SHOW COLUMNS FROM {table}');columns=[r['Field'] for r in src.fetchall() if 'GENERATED' not in r['Extra']]
            src.execute('SELECT '+','.join('`'+c+'`' for c in columns)+' FROM '+table);rows=src.fetchall()
            if rows:dst.executemany('INSERT INTO '+table+' ('+','.join('`'+c+'`' for c in columns)+') VALUES ('+','.join(['%s']*len(columns))+')',[tuple(r[c] for c in columns) for r in rows])
    stage.commit();source.close();stage.close()

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--database',default='college_navigation_gaokao_stage');parser.add_argument('--prepare-stage',action='store_true');parser.add_argument('--apply',action='store_true');parser.add_argument('--dataset');args=parser.parse_args()
    if not re.fullmatch(r'[A-Za-z0-9_]+',args.database):raise ValueError('Invalid database identifier')
    dataset_path=__import__('pathlib').Path(args.dataset) if args.dataset else DATA/'dataset.json'
    data=json.loads(dataset_path.read_text(encoding='utf-8'))
    if not args.apply:
        print('Validated dataset:',len(data['records']),'records; use --apply for migration/import (no new backups).');return
    if args.prepare_stage:prepare_stage(args.database)
    c=connect(args.database)
    before={};after={}
    with c.cursor() as q:
        q.execute("SELECT GET_LOCK('college_navigation_gaokao_import',30) AS acquired");assert q.fetchone()['acquired']==1
        q.execute('CHECKSUM TABLE school_to_province_score,major_range');before['historical_checksums']=q.fetchall()
        q.execute('SELECT COUNT(*) AS n FROM school_to_province_score');before['historical_rows']=q.fetchone()['n']
        q.execute('SHOW TABLES LIKE \'gaokao_admission\'')
        if q.fetchone():
            q.execute('SELECT COUNT(*) AS n FROM gaokao_admission');before['admissions']=q.fetchone()['n']
        else:before['admissions']=0
        q.execute('SELECT COALESCE(MAX(id),0) AS n FROM school_to_province_score')
        if q.fetchone()['n']>=1000000000:raise ValueError('Historical admission ID overlaps reserved new-query identity space')
        q.execute('CREATE TABLE IF NOT EXISTS gaokao_schema_version(version VARCHAR(32) PRIMARY KEY, applied_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)')
        q.execute("SELECT version FROM gaokao_schema_version WHERE version='20261210_04'")
        if not q.fetchone():
            migration=(ROOT/'database/migration/V20261210_04__gaokao_linked_data.sql').read_text(encoding='utf-8')
            migration=re.sub(r'(?m)^--.*$','',migration)
            for statement in migration.split(';'):
                if statement.strip():q.execute(statement)
            q.execute("INSERT INTO gaokao_schema_version(version) VALUES('20261210_04')");c.commit()
        q.execute("SELECT version FROM gaokao_schema_version WHERE version='20261210_05'")
        if not q.fetchone():
            q.execute('ALTER TABLE gaokao_admission ADD COLUMN admit_count INT NULL, ADD COLUMN max_score DECIMAL(7,2) NULL, ADD COLUMN avg_score DECIMAL(7,2) NULL')
            q.execute("INSERT INTO gaokao_schema_version(version) VALUES('20261210_05')");c.commit()
        q.execute('SELECT id,province_name FROM province');provinces={r['province_name']:r['id'] for r in q.fetchall()}
        q.execute('SELECT id,school_name,school_icon,school_province FROM school');schools=defaultdict(list)
        for r in q.fetchall():schools[norm(r['school_name'])].append(r)
        q.execute('SELECT id,major_name FROM major');majors=defaultdict(list)
        for r in q.fetchall():majors[norm(r['major_name'])].append(r['id'])
        next_school=max(s['id'] for group in schools.values() for s in group)+1
        next_major=max(i for group in majors.values() for i in group)+1
        profiles={s['name']:s for s in data['schools']};school_ids={};icons={};created_schools=created_majors=0
        source=json.loads((DATA/'sources.json').read_text(encoding='utf-8'));canonical_school_choices=[]
        for s in data['schools']:
            matches=schools[norm(s['name'])]
            if len(matches)>1:
                expected=next((provinces[p] for p in provinces if s['province'].startswith(p)),None)
                matches=[m for m in matches if str(m['school_province'])==str(expected)]
                if not matches:raise ValueError('Conflicting local school province: '+s['name'])
                matches.sort(key=lambda m:m['id'])
                canonical_school_choices.append({'name':s['name'],'candidates':[m['id'] for m in matches],'chosen':matches[0]['id'],'reason':'same verified official name and province; lowest existing local ID for new relations only; historical rows unchanged'})
            if matches:
                local=matches[0];school_id=local['id'];icon=local['school_icon']
                if not (ROOT/'src/main/resources/static/CN_Web/img/school_icon'/icon).is_file():icon='placeholder.svg'
            else:
                school_id=next_school;next_school+=1;created_schools+=1;icon='placeholder.svg'
                province=next((p for p in provinces if s['province'].startswith(p)),None)
                if not province:raise ValueError('Unknown school province')
                level=985 if s['is985'] else 211 if s['is211'] else 11 if s['isDoubleFirstClass'] else 3 if s['level']=='专科' else 0
                q.execute('INSERT INTO school(id,school_name,school_level,school_province,school_icon,school_rank,school_type1,school_type2) VALUES(%s,%s,%s,%s,%s,0,%s,%s)',(school_id,s['name'],level,provinces[province],icon,s['ownership'],s['type']))
            school_ids[s['name']]=school_id;icons[s['name']]=icon
            q.execute('INSERT INTO gaokao_school_profile(school_id,national_school_code,city,education_level,ownership,is_985,is_211,is_double_first_class,source_url,source_revision) VALUES(%s,%s,%s,%s,%s,%s,%s,%s,%s,%s) ON DUPLICATE KEY UPDATE source_revision=VALUES(source_revision)',(school_id,s['code'],s['location'],s['level'],s['ownership'],s['is985'],s['is211'],s['isDoubleFirstClass'],source['school_url'],source['school_revision']))
        relation_ids={};basic_ids={};admissions=[]
        for r in data['records']:
            # Only strip an annotation when the prefix is already an unambiguous known local basic major.
            name=norm(r['major_name']);prefix=re.split(r'\(',name,maxsplit=1)[0]
            basic=prefix if len(majors.get(prefix,[]))==1 else name
            if basic not in basic_ids:
                matches=majors.get(basic,[])
                if len(matches)==1:major_id=matches[0]
                else:
                    major_id=next_major;next_major+=1;created_majors+=1
                    q.execute('INSERT INTO major(id,major_name,type) VALUES(%s,%s,NULL)',(major_id,basic))
                basic_ids[basic]=major_id
            major_id=basic_ids[basic];school_id=school_ids[r['school_name']]
            relation_key=digest([school_id,major_id,r['major_name'],r['major_note']])
            if relation_key not in relation_ids:
                q.execute('INSERT INTO school_major(relation_key,school_id,major_id,admission_name,notes,source_url) VALUES(%s,%s,%s,%s,%s,%s) ON DUPLICATE KEY UPDATE id=LAST_INSERT_ID(id)',(relation_key,school_id,major_id,r['major_name'],r['major_note'],r['source_url']))
                relation_ids[relation_key]=q.lastrowid
            admissions.append((r['record_key'],relation_ids[relation_key],school_id,major_id,provinces[r['province']],r['year'],r['track'],r['batch'],r['major_group'],r['admission_school_code'] or None,r['admission_major_code'] or None,r['min_score'],r['min_rank'],r['subject_requirement'],r['subject_mask'],r['source_url'],r['source_file'],r['source_row'],r['source_sha256'],data['version'],r.get('admit_count'),r.get('max_score'),r.get('avg_score')))
        fields='record_key,school_major_id,school_id,major_id,province_id,data_year,admission_track,batch,major_group,admission_school_code,admission_major_code,min_score,min_rank,subject_requirement,subject_mask,source_url,source_file,source_row,source_sha256,dataset_version'
        fields+=',admit_count,max_score,avg_score'
        for i in range(0,len(admissions),500):q.executemany('INSERT INTO gaokao_admission('+fields+') VALUES('+','.join(['%s']*23)+') ON DUPLICATE KEY UPDATE record_key=VALUES(record_key)',admissions[i:i+500])
        q.execute('SELECT COUNT(*) AS n FROM gaokao_admission');after['new_admissions']=q.fetchone()['n']
        q.execute('SELECT COUNT(*) AS n FROM gaokao_admission r LEFT JOIN school_major sm ON sm.id=r.school_major_id AND sm.school_id=r.school_id AND sm.major_id=r.major_id LEFT JOIN province p ON p.id=r.province_id WHERE sm.id IS NULL OR p.id IS NULL OR r.subject_mask=0 OR r.min_score IS NULL');assert q.fetchone()['n']==0
        q.execute('CHECKSUM TABLE school_to_province_score,major_range');after['historical_checksums']=q.fetchall();assert before['historical_checksums']==after['historical_checksums']
        q.execute('SELECT data_year,COUNT(*) AS n FROM gaokao_admission GROUP BY data_year');after['years']=q.fetchall()
        q.execute('SELECT COUNT(DISTINCT school_id) AS schools,COUNT(DISTINCT major_id) AS majors,COUNT(DISTINCT school_major_id) AS school_majors FROM gaokao_admission');after.update(q.fetchone())
        c.commit()
        q.execute("SELECT RELEASE_LOCK('college_navigation_gaokao_import')")
    report={'database':args.database,'before':before,'after':after,'created_schools':created_schools,'created_majors':created_majors,'matching':'exact NFKC-normalized school name; only unique existing basic-major prefixes reused; full admission names and notes retained',
        'icons':icons,'canonical_school_choices':canonical_school_choices,'dataset_sha256':hashlib.sha256(dataset_path.read_bytes()).hexdigest(),'new_backup':False,'batch':data['version'],'inserted':after['new_admissions']-before['admissions']}
    suffix='-'+data['version'] if args.dataset else ''
    (ROOT/'runtime/output'/('gaokao-import-'+args.database+suffix+'.json')).write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps({k:v for k,v in report.items() if k!='icons'},ensure_ascii=True));c.close()

if __name__=='__main__':main()
