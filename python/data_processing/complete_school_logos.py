"""Only current navigation schools; exact-name open icon mappings, no CDN rights assumption.
Generates reviewed PNG files and an explicit proposal; --apply updates only missing icons.
Upstream lovefc/china_school_badge offers these glyphs under Apache-2.0.
"""
import argparse,hashlib,io,json,re,time,urllib.request
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import ROOT,connect
from supplement_common import CATALOG,norm

BASE=ROOT/'data/school-logos'
ICONS=ROOT/'src/main/resources/static/CN_Web/img/school_icon'
REPO='https://raw.githubusercontent.com/lovefc/china_school_badge/master/'

def fetch(path,filename,limit):
    target=BASE/filename
    if not target.exists():
        with urllib.request.urlopen(REPO+path,timeout=30) as response:raw=response.read(limit+1)
        if len(raw)>limit:raise ValueError('size limit')
        target.write_bytes(raw);time.sleep(.5)
    return target.read_bytes()

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--apply',action='store_true');a=p.parse_args()
    BASE.mkdir(parents=True,exist_ok=True)
    before=json.loads((ROOT/'runtime/output/school-logo-before.json').read_text(encoding='utf8'))
    css=fetch('css/fcicon.css','lovefc-css-fcicon.css',100000).decode('utf8')
    license=fetch('LICENSE','lovefc-LICENSE',20000).decode('utf8')
    assert 'Apache License' in license and 'Version 2.0' in license
    font=fetch('css/font/xiaohui.ttf','lovefc-xiaohui.ttf',2_000_000)
    names=dict(re.findall(r'([^\s*=]+)\s*=\s*([\w-]+)',css))
    glyphs=dict(re.findall(r'\.fc-icon-([\w-]+):before\s*\{\s*content:\s*"\\([0-9a-f]+)"',css))
    directory=json.loads((ROOT/'data/gaokao/supplements/2026/gaokao-schools.json').read_text(encoding='utf8'))['data']
    by_name={}
    for sid,s in directory.items():by_name.setdefault(norm(s['name']),[]).append(sid)
    proposed=[];failures=[]
    for school in before['missing']:
        name=school['school_name'];external=by_name.get(norm(name),[])
        item={**school,'gaokao_ids':external,'directory_source':'https://static-data.gaokao.cn/www/2.0/school/list_v2.json?a=www.gaokao.cn'}
        catalog=CATALOG.get(norm(name))
        if not catalog or str(catalog['code'])!=str(school['national_school_code']):
            failures.append({**item,'reason':'official school-code/name cannot be confirmed'});continue
        code=names.get(name)
        if not code or code not in glyphs:
            failures.append({**item,'reason':'no exact-name glyph in reviewed licensed collection; gaokao image reproduction permission unconfirmed'});continue
        ch=chr(int(glyphs[code],16));f=ImageFont.truetype(io.BytesIO(font),512)
        bbox=f.getbbox(ch);w,h=bbox[2]-bbox[0],bbox[3]-bbox[1]
        if not w or not h:raise ValueError('empty glyph')
        # Rasterize the author's exact monochrome glyph; no shape, proportion or identity edits.
        image=Image.new('RGBA',(w,h));ImageDraw.Draw(image).text((-bbox[0],-bbox[1]),ch,font=f,fill=(0,0,0,255))
        image.thumbnail((240,240),Image.Resampling.LANCZOS)
        output=Image.new('RGBA',(256,256));output.alpha_composite(image,((256-image.width)//2,(256-image.height)//2))
        filename=f'openbadge-{school["id"]}.png';dest=ICONS/filename
        output.save(dest,optimize=True)
        with Image.open(dest) as decoded:decoded.load();assert decoded.size==(256,256) and decoded.getbbox()
        assert dest.stat().st_size<50*1024
        proposed.append({**item,'filename':filename,'source_url':REPO+'css/font/xiaohui.ttf','source_sha256':hashlib.sha256(font).hexdigest(),'name_mapping_source':REPO+'css/fcicon.css','glyph':code,'codepoint':glyphs[code],'license':'Apache-2.0; author lovefc; university names/emblems remain their respective identifiers, no endorsement or trademark grant','sha256':hashlib.sha256(dest.read_bytes()).hexdigest(),'bytes':dest.stat().st_size})
    if a.apply:
        c=connect()
        with c.cursor() as q:
            for item in proposed:
                q.execute('SELECT school_icon FROM school WHERE id=%s AND school_name=%s FOR UPDATE',(item['id'],item['school_name']));current=q.fetchone()['school_icon']
                if current==item['filename']:continue
                if current!='placeholder.svg' and (ICONS/current).is_file():raise ValueError('refusing to replace existing image')
                q.execute('UPDATE school SET school_icon=%s WHERE id=%s',(item['filename'],item['id']))
        c.commit();c.close()
    # Include attribution and license in both source and JAR resources.
    (ICONS/'OPEN_BADGE_LICENSE.txt').write_text(license,encoding='utf8')
    notice='Additional monochrome school emblems: lovefc / china_school_badge (Apache-2.0).\nhttps://github.com/lovefc/china_school_badge\nExact font glyphs rasterized as 256px transparent PNG for local school identification.\nCopyright and trademark rights of universities remain with their owners. No endorsement.\nNo permission to reproduce gaokao.cn images is inferred.\n'
    (ICONS/'OPEN_BADGE_NOTICE.txt').write_text(notice,encoding='utf8')
    report={'applied':a.apply,'participants':len(before['schools']),'missing_before':len(before['missing']),'added':len(proposed),'bytes':sum(x['bytes'] for x in proposed),'still_missing':len(failures),'mapping':proposed,'failures':failures}
    (BASE/'mapping.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf8')
    print(json.dumps({k:v for k,v in report.items() if k not in ['mapping','failures']}))

if __name__=='__main__':main()
