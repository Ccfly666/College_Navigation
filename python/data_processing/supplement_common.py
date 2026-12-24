"""Small official-source supplements: bounded sequential downloads and fail-closed records."""
from pathlib import Path
import collections,hashlib,json,re,time,unicodedata,urllib.request,urllib.parse,urllib.robotparser
from bs4 import BeautifulSoup

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import ROOT,DATA,subject_mask
from clean_gaokao import norm,digest,integer

PROVINCES=json.loads((ROOT/'src/main/resources/static/data/volunteer-312-policy.json').read_text(encoding='utf-8'))['firstExamYears']
CATALOG={norm(s['name']):s for s in map(json.loads,(DATA/'raw/universities.jsonl').read_text(encoding='utf-8').splitlines()) if s.get('code') and s['level'] in ['本科','专科']}

class Collector:
    def __init__(self,batch,budget):
        self.directory=DATA/'supplements'/batch;self.directory.mkdir(parents=True,exist_ok=True)
        self.budget=budget;self.files=[];self.records=[];self.issues=[];self.robots={};self.seen=set()
    def fetch(self,url,label,limit=2_000_000):
        host=urllib.parse.urlsplit(url).netloc
        if host not in self.robots:
            robot_url=urllib.parse.urlunsplit(('https',host,'/robots.txt','',''))
            try:
                with urllib.request.urlopen(robot_url,timeout=12) as f:raw=f.read(100000).decode('utf-8',errors='replace')
                robot=urllib.robotparser.RobotFileParser();robot.parse(raw.splitlines())
                self.robots[host]={'url':robot_url,'status':'read','text':raw,'allowed':robot.can_fetch('*',url)}
                if not robot.can_fetch('*',url):raise ValueError('robots_disallow')
            except urllib.error.HTTPError as exc:
                self.robots[host]={'url':robot_url,'status':exc.code,'allowed':exc.code==404}
                if exc.code not in [404]:raise ValueError('robots_access_restricted_'+str(exc.code))
            except (TimeoutError,urllib.error.URLError):
                self.robots[host]={'url':robot_url,'status':'unavailable','allowed':None}
        elif self.robots[host].get('allowed') is False:raise ValueError('robots_disallow')
        if self.robots[host].get('text') is not None:
            robot=urllib.robotparser.RobotFileParser();robot.parse(self.robots[host]['text'].splitlines())
            if not robot.can_fetch('*',url):raise ValueError('robots_disallow_path')
        dest=self.directory/label
        if dest.exists():raw=dest.read_bytes()
        else:
            if sum(f.stat().st_size for f in self.directory.iterdir() if f.is_file())+limit>self.budget:raise ValueError('batch_budget')
            req=urllib.request.Request(url,headers={'User-Agent':'CollegeNavigation-local-educational-audit/1.0'})
            with urllib.request.urlopen(req,timeout=30) as f:
                if int(f.headers.get('Content-Length','0'))>limit:raise ValueError('file_size_limit')
                raw=f.read(limit+1)
            if len(raw)>limit:raise ValueError('file_size_limit')
            dest.write_bytes(raw);time.sleep(.35)
        info={'url':url,'file':label,'bytes':len(raw),'sha256':hashlib.sha256(raw).hexdigest()}
        if info not in self.files:self.files.append(info)
        return raw,info
    def add(self,source,school,province,year,track,major,req,score,batch='普通本科（批次未标注）',group='',note='',rank=None,source_row=0,count=None,maximum=None,average=None,department=None):
        try:
            school=CATALOG[norm(school)]['name'];major=re.sub(r'\s+','',major or '').strip()
            if province not in PROVINCES:raise ValueError('unsupported_province')
            if year not in [2025,2026] or year<PROVINCES[province]:raise ValueError('wrong_year_or_exam_mode')
            if track not in ['PHYSICS','HISTORY'] or not major or '合计' in major or '总计' in major or major in ['最低分','最高分','位次','录取专业','专业']:raise ValueError('not_major_level')
            category='物理类' if track=='PHYSICS' else '历史类';canonical=canonical_requirement(req,track);mask=subject_mask(canonical,category)
            if not mask:raise ValueError('unknown_subject_rule')
            score=integer(str(score).strip(),False);rank=integer(rank);count=integer(count)
            if not 100<=score<=750 or rank is not None and rank<=0:raise ValueError('invalid_score_or_rank')
            record={'school_name':school,'major_name':major,'major_note':note,'province':province,'year':year,'track':track,'batch':batch,'major_group':str(group or ''),'admission_school_code':'','admission_major_code':'','subject_requirement':canonical,'subject_mask':mask,'min_score':score,'min_rank':rank,'source_url':source['url'],'source_file':source['file'],'source_row':source_row,'source_sha256':source['sha256'],'raw_subject_requirement':req,'admit_count':count,'max_score':numeric_score(maximum),'avg_score':numeric_score(average),'department':department}
            identity={k:record[k] for k in ['school_name','major_name','major_note','province','year','track','batch','major_group','admission_school_code','admission_major_code','subject_requirement']}
            record['business_key']=digest(identity);record['record_key']=digest({**identity,'min_score':score,'min_rank':rank})
            if record['record_key'] not in self.seen:self.records.append(record);self.seen.add(record['record_key'])
        except (ValueError,KeyError) as exc:self.issues.append({'source':source['file'],'row':source_row,'school':school,'province':province,'year':year,'major':major,'requirement':req,'score':score,'reason':str(exc)})
    def save(self,version):
        groups=collections.defaultdict(list)
        for r in self.records:groups[r['business_key']].append(r)
        accepted=[]
        for group in groups.values():
            if len({(r['min_score'],r['min_rank']) for r in group})>1:
                for r in group:self.issues.append({'reason':'conflicting_scores','record':r})
            else:accepted.append(group[0])
        result={'version':version,'schools':[CATALOG[norm(n)] for n in sorted({r['school_name'] for r in accepted})],'records':accepted}
        (self.directory/'dataset.json').write_text(json.dumps(result,ensure_ascii=False,separators=(',',':')),encoding='utf-8')
        manifest={'version':version,'files':self.files,'raw_bytes':sum(x['bytes'] for x in self.files),'records':len(accepted),'schools':len(result['schools']),'school_counts':dict(collections.Counter(r['school_name'] for r in accepted)),'province_track':dict(collections.Counter(f"{r['province']} | {r['year']} | {r['track']}" for r in accepted)),'issues':self.issues,'robots':self.robots,'rights':'Public university numerical admissions facts with source attribution for private educational demonstration; no blanket relicense of source HTML/PDF, logos or site content. No login, payment, WAF, CAPTCHA, signatures or access-control bypass.'}
        (self.directory/'sources.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2),encoding='utf-8')
        print(json.dumps({k:manifest[k] for k in ['records','schools','school_counts','raw_bytes']},ensure_ascii=True),flush=True)
        return result

def canonical_requirement(raw,track):
    first='物理' if track=='PHYSICS' else '历史';other='历史' if first=='物理' else '物理'
    value=unicodedata.normalize('NFKC',raw or '').replace('思想政治','政治');value=re.sub(r'\s+','',value)
    value=re.sub(r'\(\d{3}\)$','',value)
    if other in value:return ''
    if value in ['不限','不限科目','不限选考科目','不提科目要求',first,'首选'+first,first+'类',first+'不限',first+'+不限',first+'+不限科目']:
        return '首选'+first+'，再选不限'
    value=re.sub(r'\(\d+门科目考生(?:均须|必须)选考方可报考\)','',value)
    value=value.replace('首选'+first,'').replace('再选','').replace('必选','').replace('选考','')
    if not re.sub(r'物理|历史|化学|生物|政治|地理|[,、+*/和]', '',value):
        tokens=re.findall(r'物理|历史|化学|生物|政治|地理',value)
        if not tokens:return ''
        secondary=[x for x in tokens if x not in ['物理','历史']]
        if not secondary:return '首选'+first+'，再选不限'
        return '首选'+first+'，再选'+'、'.join(dict.fromkeys(secondary))+('(2科必选)' if len(set(secondary))==2 else '')
    # Preserve already explicit original AND/OR rules understood by the baseline parser.
    return raw if subject_mask(raw,'物理类' if track=='PHYSICS' else '历史类') else ''

def rows(table):
    from acquire_gaokao_2026 import table_rows
    return table_rows(table)

def soup(raw):return BeautifulSoup(raw,'html.parser')


def numeric_score(value):
    try:
        number=float(str(value).strip())
        return number if 100<=number<=750 else None
    except (ValueError,TypeError):return None
