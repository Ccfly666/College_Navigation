"""Collect a bounded set of emblem candidates from each school's own public site.
Does not modify the database or existing icons. Exact identity and images require review.
Never disables TLS verification, solves challenges, or downloads from search thumbnails.
"""
import argparse, concurrent.futures, hashlib, io, json, re, time
from pathlib import Path
from urllib.parse import urljoin, urlsplit
from urllib.robotparser import RobotFileParser
import requests
from bs4 import BeautifulSoup
from PIL import Image

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import ROOT

FOLDER=ROOT/'runtime/output/SCHOOL_OFFICIAL_LOGOS_20261211'
ASSETS=ROOT/'data/school-logos/official-20261211/candidates'
UA='CollegeNavigation-emblem-review/1.0 (educational school identification)'
HEADERS={'User-Agent':UA}

def digest(raw):return hashlib.sha256(raw).hexdigest()
def save(path,value):path.write_text(json.dumps(value,ensure_ascii=False,indent=2),encoding='utf-8')
def get(url,session,limit,referer=None):
    headers=dict(HEADERS)
    if referer:headers['Referer']=referer
    with session.get(url,timeout=(6,12),headers=headers,stream=True) as r:
        r.raise_for_status()
        if int(r.headers.get('Content-Length','0') or 0)>limit:raise ValueError('oversize')
        chunks=[];size=0
        for chunk in r.iter_content(65536):
            size+=len(chunk)
            if size>limit:raise ValueError('oversize')
            chunks.append(chunk)
        return b''.join(chunks),r.url,r.headers.get('Content-Type','')

def collect(school):
    sid=school['id'];out={**school,'identity_verified':False,'pages':[],'candidates':[],'issues':[]}
    session=requests.Session();session.trust_env=not school.get('direct_transport',False);seen=set();images={};robots={}
    def allowed(url):
        host=urlsplit(url).netloc
        if host not in robots:
            try:
                raw,final,kind=get(urlsplit(url).scheme+'://'+host+'/robots.txt',session,100000)
                parser=RobotFileParser();parser.parse(raw.decode('utf-8',errors='replace').splitlines());robots[host]=parser
            except Exception:robots[host]=None
        return robots[host] is None or robots[host].can_fetch(UA,url)
    def page(url):
        if not url or url in seen:return None
        seen.add(url)
        if not allowed(url):out['issues'].append({'url':url,'reason':'robots_disallow'});return None
        try:
            raw,final,kind=get(url,session,2_000_000)
            if not ('html' in kind or b'<html' in raw[:1000].lower()):return None
            soup=BeautifulSoup(raw,'html.parser');title=soup.title.get_text(' ',strip=True) if soup.title else ''
            text=soup.get_text(' ',strip=True);name=school['school_name']
            exact=name in title or name in text or any(name in str(i.get('alt','')) for i in soup.find_all('img'))
            # A failure/challenge page, even with HTTP 200, is not an identity proof.
            if (len(text)<30 and name not in title) or any(x in title.lower() for x in ['just a moment','access denied','captcha','网页防篡改']):exact=False
            info={'url':final,'requested_url':url,'title':title,'sha256':digest(raw),'exact_school_name_present':exact}
            out['pages'].append(info)
            if exact:out['identity_verified']=True
            if not exact:return None
            is_brand=bool(re.search('校徽|标识|视觉|VI系统|校名校训',title))
            for img in soup.find_all('img'):
                src=img.get('src') or img.get('data-src') or img.get('original')
                if not src or src.startswith(('data:', 'javascript:')):continue
                ancestors=[];parent_tag=img.parent
                for _ in range(3):
                    if parent_tag is None:break
                    ancestors.append(str(parent_tag.get('class',''))+' '+str(parent_tag.get('id','')));parent_tag=parent_tag.parent
                meta=' '.join(str(img.get(k,'')) for k in ['alt','title','class','id'])+' '+src+' '+' '.join(ancestors)
                parent=img.parent.get_text(' ',strip=True)[:160] if img.parent else ''
                score=0
                if re.search('校徽|xiaohui|badge|emblem',meta,re.I):score+=90
                if re.search(r'logo|标志|标识',meta,re.I):score+=60
                if name in meta:score+=25
                if re.search('校徽|标识|校名',parent):score+=25
                if is_brand:score+=30
                if re.search(r'wechat|weixin|weibo|二维码|公众号|qrcode|erweima|code_|ewm|wx\.',meta,re.I):score-=200
                if score<25:continue
                image_url=urljoin(final,src)
                if urlsplit(image_url).scheme not in ['http','https']:continue
                if image_url not in images or score>images[image_url]['score']:
                    images[image_url]={'url':image_url,'source_page':final,'page_title':title,'context':meta[:350],'score':score}
            for link in soup.find_all('link',href=True):
                if 'icon' in ' '.join(link.get('rel',[])).lower():
                    u=urljoin(final,link['href']);images.setdefault(u,{'url':u,'source_page':final,'page_title':title,'context':'Official page linked site icon','score':45})
            for tag in soup.select('[style]'):
                meta=str(tag.get('class',''))+' '+str(tag.get('id',''))+' '+tag.get('style','')
                if re.search('logo|badge|xiaohui',meta,re.I):
                    for match in re.findall(r'url\([\s\'"]*([^\)\'" ]+)',tag.get('style','')):
                        u=urljoin(final,match);images.setdefault(u,{'url':u,'source_page':final,'page_title':title,'context':meta[:350],'score':65})
            # Some official emblems are declared as the header's CSS background, not an img element.
            # Follow only stylesheet links observed on this verified page; never guess image filenames.
            if school.get('inspect_logo_css'):
                sheets=[urljoin(final,l['href']) for l in soup.select('link[rel=stylesheet][href]')]
                sheets=[u for u in sheets if urlsplit(u).hostname==urlsplit(final).hostname and not re.search('normalize|swiper|font|element|bootstrap|animate|aos',u,re.I)]
                sheets.sort(key=lambda u:0 if re.search('master|common|style|index',u,re.I) else 1)
                for sheet in sheets[:3]:
                    try:
                        css,css_final,_=get(sheet,session,450000,final)
                        css=css.decode('utf-8',errors='replace')
                        for selector,body in re.findall(r'([^{}]+)\{([^{}]+)\}',css):
                            if not re.search('logo|badge|xiaohui',selector+' '+body,re.I):continue
                            for match in re.findall(r'url\([\s\'"]*([^\)\'" ]+)',body):
                                u=urljoin(css_final,match)
                                if urlsplit(u).scheme in ['http','https']:images.setdefault(u,{'url':u,'source_page':final,'page_title':title,'context':('Official stylesheet '+sheet+' '+selector)[:350],'score':100})
                    except Exception as exc:out['issues'].append({'url':sheet,'reason':type(exc).__name__})
            return soup,final
        except Exception as exc:
            out['issues'].append({'url':url,'reason':type(exc).__name__+': '+str(exc)[:180]});return None
    first=page(school.get('homepage'))
    if school.get('logo_page') and school['logo_page']!=school.get('homepage'):page(school['logo_page'])
    if first and len(out['pages'])<3:
        soup,url=first
        links=[urljoin(url,a['href']) for a in soup.find_all('a',href=True) if re.search('学校标识|校徽|文化标识|形象标识|学校文化|大学标识',a.get_text(strip=True))]
        for link in list(dict.fromkeys(links))[:2]:
            if urlsplit(link).hostname and urlsplit(link).hostname.split('.')[-2:]==urlsplit(url).hostname.split('.')[-2:]:page(link)
    ASSETS.mkdir(parents=True,exist_ok=True)
    for n,item in enumerate(sorted(images.values(),key=lambda x:-x['score'])[:7]):
        if not allowed(item['url']):continue
        try:
            raw,final,kind=get(item['url'],session,1_500_000,item['source_page'])
            if b'<svg' in raw[:1500]:
                # Keep the original SVG only when it is a self-contained, passive image.
                text=raw.decode('utf-8-sig')
                if re.search(r'<script|<foreignObject|\bon\w+\s*=|(?:href|url)\s*=\s*[\'"]https?://|<!ENTITY',text,re.I):raise ValueError('active_or_external_svg')
                width=height=0;ext='svg';fmt='SVG'
                view=re.search(r'viewBox=[\'"]\s*([\d.\s,-]+)',text)
                if view:
                    v=re.split(r'[,\s]+',view[1].strip());width,height=int(float(v[2])),int(float(v[3]))
            else:
                with Image.open(io.BytesIO(raw)) as img:
                    img.verify();fmt=img.format
                with Image.open(io.BytesIO(raw)) as img:
                    width,height=img.size
                    if getattr(img,'is_animated',False):raise ValueError('animated')
                ext={'PNG':'png','JPEG':'jpg','WEBP':'webp','GIF':'gif','ICO':'ico','BMP':'bmp'}.get(fmt)
                if not ext:raise ValueError('unsupported_format')
            if width*height>20_000_000:raise ValueError('oversize_pixel_dimensions')
            if min(width,height)<24:continue
            # Wide header wordmarks are retained as review candidates, never auto-approved as emblems.
            path=ASSETS/(str(sid)+'-'+str(n)+'.'+ext);path.write_bytes(raw)
            out['candidates'].append({**item,'final_url':final,'path':str(path.relative_to(ROOT)).replace('\\','/'),'format':fmt,'width':width,'height':height,'sha256':digest(raw),'bytes':len(raw),'square_ratio':round(width/height,3) if height else None})
        except Exception as exc:out['issues'].append({'url':item['url'],'reason':type(exc).__name__+': '+str(exc)[:160]})
    session.close();save(FOLDER/('school-'+str(sid)+'.json'),out);return out

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--ids',nargs='*',type=int);p.add_argument('--retry',action='store_true');a=p.parse_args()
    schools=json.loads((FOLDER/'official-sources.json').read_text(encoding='utf-8'))['schools']
    if a.ids:schools=[s for s in schools if s['id'] in a.ids]
    if not a.retry:schools=[s for s in schools if not (FOLDER/('school-'+str(s['id'])+'.json')).exists()]
    count=0
    with concurrent.futures.ThreadPoolExecutor(max_workers=5) as pool:
        for result in pool.map(collect,schools):
            count+=1
            if count%10==0 or count==len(schools):print(json.dumps({'done':count,'total':len(schools),'last':result['school_name'],'candidate_images':len(result['candidates'])},ensure_ascii=False),flush=True)
    results=[json.loads(p.read_text(encoding='utf-8')) for p in FOLDER.glob('school-*.json')]
    save(FOLDER/'collection.json',results)
    print(json.dumps({'schools_attempted':len(results),'identity_verified':sum(r['identity_verified'] for r in results),'schools_with_candidates':sum(bool(r['candidates']) for r in results),'candidate_images':sum(len(r['candidates']) for r in results)},ensure_ascii=False))

if __name__=='__main__':main()
