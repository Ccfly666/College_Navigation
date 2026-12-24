"""Explicit MySQL 8.0 migration. No new backups, per the user's existing-backup policy.
Usage: python scripts/migrate_backend.py --database college_navigation --apply
Stop application writers before running. DDL is not transactionally reversible; preserve the existing original backup.
"""

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import configuration
from pathlib import Path
import argparse,subprocess,os,re,datetime,hashlib,json
root=Path(__file__).resolve().parents[2]
parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--database',default='college_navigation');parser.add_argument('--apply',action='store_true');args=parser.parse_args()
if not re.fullmatch(r'[A-Za-z0-9_]+',args.database):raise SystemExit('Invalid database identifier')
props=configuration()
env=os.environ.copy();env['MYSQL_PWD']=props['spring.datasource.password']
base=['mysql','--default-character-set=utf8mb4','-u',props['spring.datasource.username'],'-D',args.database,'--batch','--skip-column-names']
def query(sql):return subprocess.run(base+['-e',sql],env=env,capture_output=True,check=True).stdout.decode('utf-8').strip()
exists=int(query("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='backend_schema_version'"))
if exists and query("SELECT COUNT(*) FROM backend_schema_version WHERE version='20261208_02'")=='1':
 print('Migration already applied:',args.database);raise SystemExit(0)
if not args.apply:
 print('Read database/migration/V20261208_02__query_cache_commerce.sql; use --apply to execute without creating backups.');raise SystemExit(0)
stamp=datetime.datetime.now().strftime('%Y%m%d_%H%M%S')
source=root/'database/migration/V20261208_02__query_cache_commerce.sql'
guard="SET @migration_lock=GET_LOCK('college_navigation_backend_v2',30); CREATE TEMPORARY TABLE migration_lock_guard(ok INT NOT NULL CHECK(ok=1)); INSERT INTO migration_lock_guard VALUES(@migration_lock);\n"
result=subprocess.run(base,input=(guard+source.read_text(encoding='utf-8')+"\nSELECT RELEASE_LOCK('college_navigation_backend_v2');").encode('utf-8'),env=env,capture_output=True)
if result.returncode:
 print(result.stderr.decode('utf-8',errors='replace'));print('Migration failed; stop and review the existing original backup before recovery.');raise SystemExit(result.returncode)
manifest={'database':args.database,'new_backup':False,'migration_sha256':hashlib.sha256(source.read_bytes()).hexdigest(),'admissions_remaining':int(query('SELECT COUNT(*) FROM school_to_province_score')),'quarantined':query('SELECT reason,COUNT(*) FROM admission_quarantine GROUP BY reason'),'applied_at':stamp}
(root/'runtime/output').mkdir(exist_ok=True);(root/'runtime/output'/('migration-'+args.database+'.json')).write_text(json.dumps(manifest,ensure_ascii=False,indent=2),encoding='utf-8');print(json.dumps(manifest,ensure_ascii=True))
