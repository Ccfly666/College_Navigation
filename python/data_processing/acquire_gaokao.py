"""Small, revision-pinned public-file acquisition; never clones a repository.
python scripts/acquire_gaokao.py [--download]
Raw files stay outside src/main/resources and are not packaged into the JAR.
"""
from pathlib import Path
import argparse, csv, hashlib, io, json, time, urllib.request

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / 'data/gaokao'
RAW = DATA / 'raw'
BUDGET = 300 * 1024 * 1024
SLUGS = 'hebei liaoning jiangsu fujian hubei hunan guangdong chongqing heilongjiang jilin anhui jiangxi guizhou guangxi gansu shanxi neimenggu henan sichuan yunnan shaanxi qinghai ningxia'.split()

def fetch(url, limit=2_000_000, sample=False):
    req = urllib.request.Request(url, headers={'User-Agent': 'CollegeNavigation-educational-data-audit/1.0', **({'Range': f'bytes=0-{limit-1}'} if sample else {})})
    with urllib.request.urlopen(req, timeout=45) as response:
        if not sample and int(response.headers.get('Content-Length', '0')) > limit:
            raise ValueError('File exceeds approved size')
        content = response.read(limit if sample else limit + 1)
        if not sample and len(content) > limit:
            raise ValueError('Download exceeded size limit')
        return content

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--download', action='store_true')
    args = parser.parse_args()
    DATA.mkdir(parents=True, exist_ok=True)
    RAW.mkdir(exist_ok=True)
    meta = json.loads(fetch('https://huggingface.co/api/datasets/choucsan/Gaokao-Compass-11M'))
    revision = meta['sha']
    base = f'https://huggingface.co/datasets/choucsan/Gaokao-Compass-11M/resolve/{revision}/'
    tree = json.loads(fetch(f'https://huggingface.co/api/datasets/choucsan/Gaokao-Compass-11M/tree/{revision}/data/2025?recursive=true&limit=1000'))
    (DATA/'source-tree.json').write_text(json.dumps(tree, ensure_ascii=False, indent=2), encoding='utf-8')
    card = fetch(base+'README.md')
    (DATA/'GaokaoCompass-README.md').write_bytes(card)
    (DATA/'GaokaoCompass-LICENSE.txt').write_bytes(fetch('https://raw.githubusercontent.com/choucisan/GaokaoCompass/main/LICENSE'))
    school_repo = json.loads(fetch('https://api.github.com/repos/roy-tian/cn-universities'))
    school_branch = school_repo['default_branch']
    (DATA/'cn-universities-LICENSE.txt').write_bytes(fetch(f'https://raw.githubusercontent.com/roy-tian/cn-universities/{school_branch}/LICENSE'))
    (DATA/'cn-universities-NOTICE.md').write_bytes(fetch(f'https://raw.githubusercontent.com/roy-tian/cn-universities/{school_branch}/NOTICE.md'))
    schools_meta = json.loads(fetch('https://api.github.com/repos/roy-tian/cn-universities/commits/'+school_branch))
    schools_rev = schools_meta['sha']
    schools_url = f'https://raw.githubusercontent.com/roy-tian/cn-universities/{schools_rev}/data/universities.jsonl'
    school_data = fetch(schools_url)
    (RAW/'universities.jsonl').write_bytes(school_data)
    manifest = {'revision': revision, 'license': 'MIT (dataset card; upstream source rights not independently granted)',
                'school_revision': schools_rev, 'school_url': schools_url, 'budget_bytes': BUDGET, 'files': [], 'missing': []}
    for slug in SLUGS:
        path = f'data/2025/{slug}/major-admission.csv'
        item = next((x for x in tree if x['path'] == path), None)
        if not item:
            manifest['missing'].append(path)
            continue
        url = base+path
        dest = RAW/(slug+'-2025-major.csv')
        if args.download:
            if sum(f.stat().st_size for f in RAW.iterdir()) + item['size'] > BUDGET:
                raise ValueError('Raw download budget reached')
            if not dest.exists() or dest.stat().st_size != item['size']:
                dest.write_bytes(fetch(url+'?download=true', item['size']))
            content = dest.read_bytes()
            assert len(content) == item['size']
        else:
            content = fetch(url, 12000, sample=True)
        rows = list(csv.DictReader(io.StringIO(content.decode('utf-8-sig', errors='replace').rsplit('\n', 1)[0])))
        entry = {'path': path, 'url': url, 'expected_bytes': item['size'], 'download_bytes': len(content),
                 'sha256': hashlib.sha256(content).hexdigest(), 'sample_only': not args.download,
                 'sample': rows[:2], 'categories': sorted(set(r['category'] for r in rows)),
                 'requirements': sorted(set(r['subject_req'] for r in rows))}
        manifest['files'].append(entry)
        print(json.dumps({k:entry[k] for k in ['path','expected_bytes','categories','requirements']}, ensure_ascii=True), flush=True)
        time.sleep(.15)
    manifest['raw_bytes'] = sum(f.stat().st_size for f in RAW.iterdir())
    (DATA/('sources.json' if args.download else 'source-samples.json')).write_text(json.dumps(manifest, ensure_ascii=False, indent=2), encoding='utf-8')
    print('raw_bytes', manifest['raw_bytes'])

if __name__ == '__main__':
    main()
