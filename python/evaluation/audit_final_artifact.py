"""Read-only final source/build/JAR consistency and private-key packaging audit."""
import hashlib,json,zipfile,xml.etree.ElementTree as ET
from pathlib import Path

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import ROOT

def main():
    jar_path=ROOT/'runtime/College_Navigation.jar'
    initial=json.loads((ROOT/'runtime/output/final-build-input-hashes.json').read_text(encoding='utf8'))
    changed=[name for name,digest in initial.items() if not (ROOT/name).is_file() or hashlib.sha256((ROOT/name).read_bytes()).hexdigest()!=digest]
    current={p.relative_to(ROOT).as_posix() for folder in ['src/main','src/test'] for p in (ROOT/folder).rglob('*') if p.is_file()}|{'pom.xml'}
    changed.extend(sorted(current-set(initial)))
    assert not changed,('Source changed during final build',changed)
    resources=[];classes=[];excluded=[];private=[]
    for p in [ROOT/'runtime/config/ai-api-key.txt',ROOT/'runtime/config/jwt-secret.key']:
        if p.is_file() and len(p.read_bytes().strip())>=16:private.append(p.read_bytes().strip())
    with zipfile.ZipFile(jar_path) as jar:
        names=set(jar.namelist())
        bad=[n for n in names if any(piece in n for piece in ['/data/gaokao/','/runtime/output/','/supplements/','/scripts/']) or n.endswith(('ai-api-key.txt','jwt-secret.key','local.properties','/.env'))]
        assert not bad,('Forbidden private/raw files in JAR',bad)
        for path in (ROOT/'src/main/resources').rglob('*'):
            if not path.is_file():continue
            relative=path.relative_to(ROOT/'src/main/resources').as_posix();entry='BOOT-INF/classes/'+relative
            if path.name.startswith('.') or path.name.endswith('.crc'):
                if entry not in names:excluded.append(relative);continue
            assert entry in names,('Missing exact-case resource',relative)
            raw=jar.read(entry);assert raw==path.read_bytes(),('Stale packaged resource',relative)
            assert not any(key in raw for key in private),('Private key included',relative)
            resources.append(relative)
        for path in (ROOT/'target/classes').rglob('*.class'):
            relative=path.relative_to(ROOT/'target/classes').as_posix();raw=jar.read('BOOT-INF/classes/'+relative);assert raw==path.read_bytes();assert not any(key in raw for key in private),relative;classes.append(relative)
        config=jar.read('BOOT-INF/classes/application.yml').decode('utf8')
        assert 'spring.datasource.password=${DB_PASSWORD:}' in config
        assert 'runtime/config/local.properties' in config
        for required in ['ai/user-rate-limit.lua','static/CN_Web/img/school_icon/placeholder.svg']:
            assert 'BOOT-INF/classes/'+required in names
        lua=[n for n in names if n.endswith('.lua')];assert len(lua)>=1
    suites=[]
    for path in sorted((ROOT/'target/surefire-reports').glob('TEST-*.xml')):
        xml=ET.parse(path).getroot();suites.append({k:xml.attrib[k] for k in ['name','tests','failures','errors','skipped','time']})
    stats={key:sum(int(s[key]) for s in suites) for key in ['tests','failures','errors','skipped']}
    assert stats['tests']>0 and stats['failures']==stats['errors']==stats['skipped']==0
    for name in ['RabbitLiveTest','RedisCacheTest','AiRateLimiterTest']:assert any(name in s['name'] and int(s['tests'])>1 for s in suites),name
    report={'passed':True,'jar':str(jar_path),'jar_sha256':hashlib.sha256(jar_path.read_bytes()).hexdigest(),'jar_bytes':jar_path.stat().st_size,'source_snapshot_unchanged':True,'resource_files_equal':len(resources),'class_files_equal':len(classes),'expected_unused_crc_excluded':excluded,'lua':lua,'private_key_files_in_jar':False,'actual_private_keys_absent':True,'database_password_externalized':True,'raw_admission_files_in_jar':False,'tests':stats,'suites':suites}
    (ROOT/'runtime/output/final-artifact-audit.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf8')
    print(json.dumps({k:v for k,v in report.items() if k not in ['suites','lua','expected_unused_crc_excluded']}))

if __name__=='__main__':main()
