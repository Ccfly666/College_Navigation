"""Shared local MySQL configuration. Credentials are never included in reports."""
from pathlib import Path
import os, re
import pymysql

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / 'data/gaokao'
COMBINATIONS = ['物化生','物化政','物化地','物生政','物生地','物地政','历化地','历化生','历化政','历生政','历生地','历地政']

def configuration():
    """Resolve environment/private local settings without storing credentials in the repo."""
    local = {}
    private = ROOT / 'runtime/config/local.properties'
    if private.is_file():
        local = {k: bytes(v, 'ascii').decode('unicode_escape')
                 for k, v in re.findall(r'^([^#\s=]+)=(.*)$', private.read_text(encoding='ascii'), re.M)}
    return {
        'spring.datasource.url': os.environ.get('SPRING_DATASOURCE_URL',
            local.get('DB_URL', 'jdbc:mysql://localhost:3306/college_navigation')),
        'spring.datasource.username': os.environ.get('SPRING_DATASOURCE_USERNAME',
            local.get('DB_USERNAME', 'root')),
        'spring.datasource.password': os.environ.get('SPRING_DATASOURCE_PASSWORD',
            local.get('DB_PASSWORD', '')),
    }

def connect(database='college_navigation', autocommit=False):
    props = configuration()
    url = os.environ.get('SPRING_DATASOURCE_URL', props['spring.datasource.url'])
    match = re.match(r'jdbc:mysql://([^/:]+)(?::(\d+))?/', url)
    return pymysql.connect(host=match[1], port=int(match[2] or 3306),
        user=os.environ.get('SPRING_DATASOURCE_USERNAME', props['spring.datasource.username']),
        password=os.environ.get('SPRING_DATASOURCE_PASSWORD', props['spring.datasource.password']),
        database=database, charset='utf8mb4', autocommit=autocommit,
        cursorclass=pymysql.cursors.DictCursor)

def subject_mask(text, category):
    """Fail closed. Only explicit unrestricted, AND and explicitly numbered OR rules."""
    first = {'物理类':'物理','历史类':'历史'}.get(category)
    if not first or not text:
        return 0
    value = text.strip().replace('思想政治','政治').replace('（','(').replace('）',')').replace('，',',').replace('＋','+').replace('＊','*')
    other = '历史' if first == '物理' else '物理'
    if other in value:
        return 0
    if value in [first, '首选'+first, '必选'+first, first+'+不限', '首选'+first+',再选不限']:
        required = []
        any_of = False
    else:
        value = re.sub(r'^首选'+first+r',再选', '', value)
        value = re.sub(r'^'+first+r'[,、+*]', '', value)
        any_of = bool(re.search(r'\([234](?:科|门)?选1\)$', value))
        value = re.sub(r'\([234](?:科|门)?(?:必选|均须选考|选1)\)$', '', value)
        required = re.findall('化学|生物|政治|地理', value)
        if not required or re.sub(r'化学|生物|政治|地理|[,、+*/\s]', '', value):
            return 0
    tokens = {'物理':'物','历史':'历','化学':'化','生物':'生','政治':'政','地理':'地'}
    needed = {tokens[s] for s in required}
    return sum(1<<i for i,c in enumerate(COMBINATIONS) if c[0] == tokens[first]
               and (bool(needed & set(c)) if any_of else needed <= set(c)))
