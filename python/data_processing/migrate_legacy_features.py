"""Incremental wallet/reaction migration. No project/database copies are made.
python scripts/migrate_legacy_features.py --database college_navigation --apply
Stop business writers before applying. Uses private local DB configuration.
"""
from pathlib import Path
import argparse, hashlib, json, re
from decimal import Decimal

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import connect, ROOT

VERSION = '20261210_06'
SOURCE = ROOT / 'database/migration/V20261210_06__wallet_reactions.sql'

def evidence(cur):
    result = {}
    for table in ['user', 'user_comment', 'shop_order', 'shop_order_item', 'gaokao_admission', 'school_to_province_score']:
        cur.execute('SELECT * FROM `' + table + '`')
        rows = cur.fetchall()
        # Compare numeric amounts canonically across INT -> DECIMAL, without writing any user data to reports.
        if table == 'user':
            for row in rows:
                row['money'] = str(Decimal(row['money']).quantize(Decimal('.01')))
        values = sorted(json.dumps(row, ensure_ascii=False, sort_keys=True, default=str) for row in rows)
        result[table] = {'count':len(rows),'sha256':hashlib.sha256('\n'.join(values).encode()).hexdigest()}
    return result

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--database', default='college_navigation')
    parser.add_argument('--apply', action='store_true')
    args=parser.parse_args()
    if not re.fullmatch('[A-Za-z0-9_]+',args.database):raise SystemExit('Invalid database name')
    if not args.apply:print('Review '+str(SOURCE)+'; --apply required to run.');return
    with connect(args.database, autocommit=True) as con:
        with con.cursor() as cur:
            cur.execute("SELECT GET_LOCK('college_legacy_20261210_06',30) ok")
            if cur.fetchone()['ok']!=1:raise RuntimeError('Migration already running')
            try:
                before=evidence(cur)
                cur.execute('SELECT COUNT(*) n FROM user WHERE money IS NULL')
                if cur.fetchone()['n']:raise RuntimeError('Null balance requires explicit review; no balance has been changed')
                text=re.sub(r'--[^\n]*','',SOURCE.read_text(encoding='utf-8'))
                for sql in text.split(';'):
                    if sql.strip():cur.execute(sql)
                cur.execute('CREATE TABLE IF NOT EXISTS backend_schema_version(version VARCHAR(64) PRIMARY KEY,applied_at DATETIME NOT NULL)')
                cur.execute('INSERT IGNORE INTO backend_schema_version VALUES(%s,CURRENT_TIMESTAMP)',(VERSION,))
                after=evidence(cur)
                if before!=after:raise RuntimeError('Historical row checksums changed; review migration')
                report={'database':args.database,'version':VERSION,'migration_sha256':hashlib.sha256(SOURCE.read_bytes()).hexdigest(),'historical_rows_unchanged':True,'before':before,'after':after,'new_backup':False}
                folder=ROOT/'runtime/output/LEGACY_FEATURE_20261210';folder.mkdir(parents=True,exist_ok=True)
                (folder/('migration-'+args.database+'.json')).write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
                print(json.dumps({'database':args.database,'version':VERSION,'historical_rows_unchanged':True}))
            finally:cur.execute("SELECT RELEASE_LOCK('college_legacy_20261210_06')")

if __name__=='__main__':main()
