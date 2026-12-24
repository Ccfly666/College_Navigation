"""Download a small set of university-published 2026 subject-level result tables.
Only public HTML numeric facts, no images, no authentication or access bypass.
"""
from pathlib import Path
import argparse, csv, hashlib, io, json, re, time, urllib.parse
from bs4 import BeautifulSoup
from acquire_gaokao import fetch

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import DATA, ROOT

def table_rows(table):
    """Expand HTML rowspan/colspan, preserving first-subject/group relationships."""
    grid, occupied = [], {}
    for ri,tr in enumerate(table.find_all('tr')):
        row, ci = [], 0
        for cell in tr.find_all(['td','th'], recursive=False):
            while (ri,ci) in occupied:
                row.append(occupied[(ri,ci)]); ci += 1
            text = cell.get_text('', strip=True)
            rs,cs = int(cell.get('rowspan',1)),int(cell.get('colspan',1))
            for dr in range(rs):
                for dc in range(cs): occupied[(ri+dr,ci+dc)] = text
            for dc in range(cs): row.append(text)
            ci += cs
        while (ri,ci) in occupied:
            row.append(occupied[(ri,ci)]);ci += 1
        grid.append(row)
    return grid

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--offline',action='store_true');args=parser.parse_args()
    raw = DATA/'raw';raw.mkdir(parents=True, exist_ok=True)
    provinces = json.loads((ROOT/'src/main/resources/static/data/volunteer-312-policy.json').read_text(encoding='utf-8'))['firstExamYears']
    links = {}
    for page in range(1,5):
        url = 'https://zsb.xujc.com/2026n/list'+('' if page==1 else str(page))+'.htm'
        cached=raw/f'xujc-2026-index-{page}.html'
        content = cached.read_bytes() if args.offline else fetch(url, 600_000)
        (raw/f'xujc-2026-index-{page}.html').write_bytes(content)
        soup = BeautifulSoup(content,'html.parser')
        for a in soup.select('a[href]'):
            title = a.get_text('',strip=True)
            if not re.fullmatch(r'2026年.+普通类录取情况统计表', title):continue
            province = next((p for p in provinces if p in title), None)
            if province: links[province] = urllib.parse.urljoin(url,a['href'])
        time.sleep(.5)
    manifest, records, issues = [], [], []
    fields = ['province','year','category','batch','university_code','university_name','major_group','major_code','major_name','major_note','subject_req','min_score','min_rank','max_score','avg_score','admit_count','school_province','school_nature','is_985','is_211','source_url','source_line']
    for province,url in sorted(links.items()):
        filename = 'xujc-2026-'+hashlib.sha256(province.encode()).hexdigest()[:8]+'.html'
        content = (raw/filename).read_bytes() if args.offline else fetch(url, 600_000)
        (raw/filename).write_bytes(content)
        soup = BeautifulSoup(content,'html.parser')
        found=0
        for table in soup.select('.wp_articlecontent table'):
            rows=table_rows(table)
            if not rows:continue
            header=rows[0]
            if not (('专业' in header or '专业名称' in header) and '最低分' in header):continue
            for line,row in enumerate(rows[1:],2):
                if len(row)!=len(header):issues.append({'url':url,'row':row,'reason':'irregular_table'});continue
                item=dict(zip(header,row));req=item.get('选考科目',item.get('选考科目要求',''));original_req=req
                if province=='福建':
                    first='物理' if '物理' in item.get('首选科目','') else '历史' if '历史' in item.get('首选科目','') else None
                    secondary='化学' if re.fullmatch(r'500\s*选考化学',req) else '不限' if re.fullmatch(r'999\s*不限选考科目',req) else None
                    req='首选'+first+'，再选'+secondary if first and secondary else ''
                category='物理类' if '物理' in req else '历史类' if '历史' in req else ''
                if not category:issues.append({'url':url,'row':row,'reason':'unknown_track'});continue
                record=dict.fromkeys(fields,'')
                record.update(province=province,year='2026',category=category,batch='普通本科（批次未标注）',university_name='厦门大学嘉庚学院',
                    major_name=item.get('专业',item.get('专业名称','')),major_group=item.get('投档单位',''),subject_req=req,min_score=item['最低分'],
                    max_score=item.get('最高分',''),avg_score=item.get('平均分',''),admit_count=item.get('录取人数',''),
                    school_province='福建',school_nature='民办',is_985='0',is_211='0',source_url=url,source_line=str(line))
                if province=='福建':record['major_note']='原表首选科目：'+item.get('首选科目','')+'；原表选考科目：'+original_req
                records.append(record);found+=1
        manifest.append({'province':province,'url':url,'file':filename,'bytes':len(content),'sha256':hashlib.sha256(content).hexdigest(),'rows':found})
        print(province.encode('unicode_escape').decode(),found,flush=True);time.sleep(.6)
    with (raw/'xujc-2026-major.csv').open('w',encoding='utf-8-sig',newline='') as f:
        writer=csv.DictWriter(f,fieldnames=fields);writer.writeheader();writer.writerows(records)
    (DATA/'official-2026-sources.json').write_text(json.dumps({'files':manifest,'issues':issues,
        'rights':'University copyright; no open data license found. Extracted numeric admissions facts with attribution for local educational reference; HTML retained locally for verification, not included in JAR. No logo reuse permission inferred.',
        'robots':'/robots.txt returned 404; small sequential public-page requests, no access controls bypassed.'},ensure_ascii=False,indent=2),encoding='utf-8')
    print('records',len(records))

if __name__=='__main__':main()
