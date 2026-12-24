"""Freeze the visually reviewed candidate choices; never generates/edits image pixels."""
import hashlib,itertools,json
from pathlib import Path
from PIL import Image

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import ROOT
FOLDER=ROOT/'runtime/output/SCHOOL_OFFICIAL_LOGOS_20261211'

# Explicit choices after contact-sheet review. These replace QR/menu/social/recruitment
# candidates and prefer the matching colored emblem or the institution's original wordmark.
CHOICES='''914-1.png 1025-0.png 1028-extra-0.jpg 1029-0.png 1032-5.png 1038-0.png
1040-1.png 1044-6.png 1047-0.png 1048-0.png 1053-0.png 1055-2.png 1062-2.jpg
1065-4.png 1073-1.png 1074-2.png 1075-0.png 1080-0.png 1082-0.png 1083-1.png
1085-1.ico 1089-extra-0.png 1093-5.png 1103-0.png 1107-2.ico 1116-5.png
1119-0.png 1121-0.png 1127-6.jpg 1128-0.png 1129-0.png 1132-3.png 1135-0.png
1138-0.png 1139-0.png 1149-0.png 1153-0.png 1154-0.png 1155-0.png 1158-2.png
1160-6.png 1165-0.png 1168-1.png 1172-0.png 1173-3.png 1181-1.png 1182-0.png
1184-0.png 1185-6.png 1187-1.ico 1188-0.png 1192-0.png 1194-0.png 1196-1.png'''.split()

def rank(c):
    square=.75<=c['width']/c['height']<=1.33
    return c['score']+(100 if square and min(c['width'],c['height'])>=100 else 65 if square else 0)+(10 if c['format']=='ICO' else 0)

def main():
    rows=[json.loads(p.read_text(encoding='utf-8')) for p in FOLDER.glob('school-*.json')]
    by={r['id']:r for r in rows}
    selected={r['id']:max(r['candidates'],key=rank) for r in rows if r['identity_verified'] and r['candidates']}
    for name in CHOICES:
        sid=int(name.split('-')[0]);options=[c for c in by[sid]['candidates'] if Path(c['path']).name==name]
        if len(options)!=1:raise ValueError('Reviewed source changed: '+name)
        selected[sid]=options[0]
    result=[]
    for sid,c in sorted(selected.items()):
        school=by[sid];path=ROOT/c['path'];raw=path.read_bytes()
        if c['width']*c['height']>20_000_000:raise ValueError('Oversized source requires separate processing approval/review')
        if hashlib.sha256(raw).hexdigest()!=c['sha256']:raise ValueError('Candidate changed: '+str(path))
        if c['format']=='SVG':raise ValueError('SVG requires separate visual review')
        with Image.open(path) as image:
            image.load();rgba=image.convert('RGBA');step=max(1,image.width*image.height//4000)
            sample=list(itertools.islice(rgba.getdata(),0,None,step));visible=[(r,g,b) for r,g,b,a in sample if a>=64]
            if not visible:raise ValueError('Empty image')
            transparent=rgba.getextrema()[3][0]<16
            white=sum(min(rgb)>200 and max(rgb)-min(rgb)<45 for rgb in visible)/len(visible)
        kind='standalone_emblem' if .65<=c['width']/c['height']<=1.5 else 'official_emblem_wordmark'
        if c['format']=='ICO':kind='official_site_icon'
        if sid==1129:kind='official_joint_wordmark'
        note=''
        if sid in [1042,1100]:note='官网现用标识；徽内文字可能沿用升格前校名，不擅自重绘。'
        if sid==1129:note='官网现用海南医科大学与海南省医学科学院联合标识原图，未裁切。'
        if kind=='official_site_icon' and min(c['width'],c['height'])<48:note='官网明确链接的32像素站点图标，原始分辨率较低，未生成或放大改写。'
        result.append({'id':sid,'school_name':school['school_name'],'national_school_code':school.get('national_school_code'),
            'homepage':school.get('homepage'),'filename':'of-'+str(sid)+path.suffix.lower(),'kind':kind,
            'display_background':'#234665' if transparent and white>.60 else None,
            'review':'Visual review; QR, menu, social, recruitment and government icons excluded','note':note,**c})
    (FOLDER/'approved.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps({'approved':len(result),'dark_background':sum(bool(x['display_background']) for x in result),'bytes':sum(x['bytes'] for x in result),
        'types':{k:sum(x['kind']==k for x in result) for k in {x['kind'] for x in result}}},ensure_ascii=False))

if __name__=='__main__':main()
