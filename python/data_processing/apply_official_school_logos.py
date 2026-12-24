"""Apply only the manually reviewed missing-school emblems. Original image bytes remain intact.
python scripts/apply_official_school_logos.py --apply
No project or database backups; integrity evidence is counts and SHA256 only.
"""
import argparse,hashlib,json,re,shutil
from pathlib import Path
from PIL import Image

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import ROOT,connect

FOLDER=ROOT/'runtime/output/SCHOOL_OFFICIAL_LOGOS_20261211'
ICONS=ROOT/'src/main/resources/static/CN_Web/img/school_icon'

def fingerprint(cur):
    result={}
    tables=['school','user','user_comment','goods','shopcar','shop_order','shop_order_item',
            'wallet_transaction','comment_reaction','gaokao_admission','school_to_province_score',
            'school_major','gaokao_school_profile','major','province','major_range']
    for table in tables:
        cur.execute('SELECT * FROM `'+table+'`');rows=cur.fetchall()
        if table=='school':
            for row in rows:row.pop('school_icon',None)
        text=sorted(json.dumps(r,ensure_ascii=False,sort_keys=True,default=str) for r in rows)
        result[table]={'count':len(rows),'sha256':hashlib.sha256('\n'.join(text).encode()).hexdigest()}
    return result

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--apply',action='store_true');args=parser.parse_args()
    approved=json.loads((FOLDER/'approved.json').read_text(encoding='utf-8'))
    baseline=json.loads((FOLDER/'baseline.json').read_text(encoding='utf-8'));old={r['id']:r for r in baseline['missing']}
    existing={r['school_icon']:hashlib.sha256((ICONS/r['school_icon']).read_bytes()).hexdigest()
              for r in baseline['schools'] if r['id'] not in old}
    for item in approved:
        if item['id'] not in old or item['school_name']!=old[item['id']]['school_name']:raise ValueError('School identity changed')
        if not re.fullmatch(r'of-\d+\.(png|jpg|ico|webp|gif)',item['filename']):raise ValueError('Unsafe filename')
        if len(item['filename'])>15:raise ValueError('Legacy field length exceeded')
        raw=(ROOT/item['path']).read_bytes()
        if hashlib.sha256(raw).hexdigest()!=item['sha256']:raise ValueError('Unreviewed asset change')
        with Image.open(ROOT/item['path']) as image:image.verify()
        dest=ICONS/item['filename']
        if dest.exists() and hashlib.sha256(dest.read_bytes()).hexdigest()!=item['sha256']:raise ValueError('Existing file differs: '+str(dest))
    if not args.apply:print('Reviewed proposal:',len(approved),'schools; --apply required');return
    with connect() as con:
        with con.cursor() as cur:
            before=fingerprint(cur)
            for item in approved:
                cur.execute('SELECT school_name,school_icon FROM school WHERE id=%s FOR UPDATE',(item['id'],));now=cur.fetchone()
                if not now or now['school_name']!=item['school_name']:raise ValueError('School changed')
                if now['school_icon'] not in [old[item['id']]['school_icon'],item['filename']]:raise ValueError('Refusing concurrent/previous valid icon replacement')
                shutil.copyfile(ROOT/item['path'],ICONS/item['filename'])
                cur.execute('UPDATE school SET school_icon=%s WHERE id=%s AND school_name=%s',(item['filename'],item['id'],item['school_name']))
            after=fingerprint(cur)
            if before!=after:raise ValueError('Non-icon data changed')
            # Use the existing cache outbox contract. Redis is currently stopped; the normal
            # dispatcher retries until these namespaces can be invalidated after restart.
            cur.execute("SELECT id FROM backend_outbox WHERE event_type='CACHE_INVALIDATE' AND aggregate_key='volunteer,reference' AND payload='volunteer,reference' AND status='NEW' ORDER BY id LIMIT 1")
            pending=cur.fetchone()
            if pending:outbox_id=pending['id']
            else:
                cur.execute("INSERT INTO backend_outbox(event_type,aggregate_key,payload,status,created_at,next_attempt_at) VALUES('CACHE_INVALIDATE','volunteer,reference','volunteer,reference','NEW',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)")
                outbox_id=cur.lastrowid
        con.commit()
    for name,sha in existing.items():
        if hashlib.sha256((ICONS/name).read_bytes()).hexdigest()!=sha:raise ValueError('Existing icon bytes changed')
    rules=['/* Official source images remain byte-for-byte originals. Display reversed white marks on a dark field. */',
           '.major_data_area img[src*="/of-"]{object-fit:contain;border-radius:4px;}']
    for item in approved:
        if item['display_background']:rules.append('.major_data_area img[src$="/'+item['filename']+'"]{background-color:'+item['display_background']+';}')
    (ROOT/'src/main/resources/static/CN_Web/CSS/official-school-logos.css').write_text('\n'.join(rules)+'\n',encoding='utf-8')
    index=ROOT/'src/main/resources/static/CN_Web/HTML/index.html';text=index.read_text(encoding='utf-8')
    if '../CSS/official-school-logos.css' not in text:
        text=text.replace('<link rel="stylesheet" href="../CSS/layout-fixes.css">','<link rel="stylesheet" href="../CSS/layout-fixes.css">\n    <link rel="stylesheet" href="../CSS/official-school-logos.css">')
        index.write_text(text,encoding='utf-8')
    keys=['id','school_name','national_school_code','filename','kind','source_page','page_title','url','final_url','sha256','bytes','width','height','display_background','note']
    public={'verified_at':'2026-12-11','purpose':'School identity display only; not an institutional endorsement.',
        'rights':'Institution identifiers belong to the respective schools. Official availability is not a blanket open-source/commercial license. Prior Apache-licensed glyphs retain their separate license.',
        'images':[{k:item.get(k) for k in keys} for item in approved]}
    (ICONS/'OFFICIAL_SOURCES_20261211.json').write_text(json.dumps(public,ensure_ascii=False,indent=2),encoding='utf-8')
    (ICONS/'OFFICIAL_LOGO_NOTICE.txt').write_text('Official school emblems/wordmarks: original image files from the corresponding public institution sites.\nSource pages, asset URLs, date, dimensions and hashes: OFFICIAL_SOURCES_20261211.json.\nNo image generation, reshaping, recoloring or claim of school endorsement.\nSome marks are the institution\'s official wordmark combination or linked site icon; not all are standalone round emblems.\nThe 2026-12-10 Apache-2.0 font glyphs are separately attributed in OPEN_BADGE_LICENSE.txt and OPEN_BADGE_NOTICE.txt.\n',encoding='utf-8')
    remaining=[r for r in baseline['missing'] if r['id'] not in {x['id'] for x in approved}]
    proof={'date':'2026-12-11','database':'college_navigation','participants':len(baseline['schools']),
        'missing_before':len(baseline['missing']),'added':len(approved),'covered_after':len(baseline['schools'])-len(remaining),
        'missing_after':len(remaining),'remaining':remaining,'asset_bytes':sum(i['bytes'] for i in approved),
        'existing_valid_icons_unchanged':len(existing),'before':before,'after':after,'non_icon_data_unchanged':True,
        'cache_outbox_id':outbox_id,'cache_namespaces':['volunteer','reference'],'redis_state':'not listening; pending existing outbox dispatcher',
        'new_backup':False,'original_asset_bytes_preserved':True}
    (FOLDER/'application-proof.json').write_text(json.dumps(proof,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps({k:proof[k] for k in ['added','covered_after','missing_after','asset_bytes','existing_valid_icons_unchanged','non_icon_data_unchanged','cache_outbox_id']},ensure_ascii=False))

if __name__=='__main__':main()
