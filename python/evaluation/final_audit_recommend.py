"""A/B/C/D recommendation effectiveness audit on isolated temporary accounts."""
import copy, json, os, re, sys, time
from pathlib import Path
import requests
sys.path.insert(0, str(Path(__file__).resolve().parent))

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import connect

ROOT = Path(__file__).resolve().parents[2]
(ROOT / 'runtime' / 'output').mkdir(parents=True, exist_ok=True)
OUT = ROOT / 'runtime/output/final-audit-20261224'
OUT.mkdir(parents=True, exist_ok=True)
BASE = 'http://127.0.0.1:18096'
DB = 'college_navigation_stage_20261208_224634_verified'
USERS = ['evala', 'evalb', 'evalc', 'evald', 'evaltemp']
PASSWORD = os.environ.get('EVAL_PASSWORD', '')
DEMO_PASSWORD = os.environ.get('DEMO_PASSWORD', '')
if not PASSWORD:
    raise RuntimeError('Set EVAL_PASSWORD for disposable evaluation accounts; credentials are not stored in source.')
if not DEMO_PASSWORD:
    raise RuntimeError('Set DEMO_PASSWORD for demo personas; credentials are not stored in source.')
PERSONAS = ['cc', 'demo_med', 'demo_law', 'demo_biz', 'demo_skill']


def login(user):
    s = requests.Session()
    r = s.post(BASE + '/identify', json={'username': user, 'password': PASSWORD if user in USERS else DEMO_PASSWORD}, timeout=15)
    r.raise_for_status(); assert r.json()['code'] == 1, r.text
    s.headers['Authorization'] = 'Bearer ' + r.json()['data']['token']
    return s


def call(s, method, path, body=None, expected=200):
    r = s.request(method, BASE + path, json=body, timeout=40)
    if r.status_code != expected:
        raise RuntimeError(f'{method} {path} {r.status_code}: {r.text[:240]}')
    if expected != 200: return r.json()
    x = r.json(); assert x['code'] == 1, x
    return x['data']


def cleanup():
    c = connect(DB, True)
    marks = ','.join(['%s'] * len(USERS))
    with c.cursor() as q:
        for table, col in [('volunteer_plan_item', 'plan_id'), ('volunteer_plan', 'owner'), ('candidate_profile', 'owner'),
                           ('user_favorite', 'owner'), ('user_search_history', 'owner'), ('ai_user_memory', 'owner'),
                           ('user', 'username')]:
            if table == 'volunteer_plan_item':
                q.execute(f"DELETE i FROM volunteer_plan_item i JOIN volunteer_plan p ON p.id=i.plan_id WHERE p.owner IN ({marks})", USERS)
            else:
                q.execute(f"DELETE FROM {table} WHERE {col}={marks}" if False else f"DELETE FROM {table} WHERE {col} IN ({marks})", USERS)
    c.close()


def answers_for(scores):
    # 20 questions per RIASEC dimension, answer 1 = +5; remaining answer 2.
    a = [2] * 124
    for i, code in enumerate('RIASEC'):
        n = max(0, min(20, round(scores.get(code, 0) / 5)))
        for j in range(n): a[i * 20 + j] = 1
    return a


def measure(s, profile, k=10):
    g = {'k': k, 'strategy': 'COMPOSITE', 'risk': 'BALANCED', 'schoolCap': 3,
         'profileVersion': profile['version'], 'items': [], 'excluded': []}
    t = time.perf_counter(); preview = call(s, 'POST', '/api/smart/preview', g); elapsed = (time.perf_counter() - t) * 1000
    return preview, elapsed


def metrics(preview, profile, favs):
    items = preview['items']; prefer = profile.get('prefer', {})
    maj_ids = {int(x) for x in prefer.get('major', []) if str(x).isdigit()}
    cats = set(prefer.get('category', []))
    provs = set(prefer.get('province', [])); cities = set(prefer.get('city', []))
    fav_major = {f['object_id'] for f in favs if f['object_type'] == 'major'}
    fav_rel = {f['object_id'] for f in favs if f['object_type'] == 'relation'}
    fav_school = {f['object_id'] for f in favs if f['object_type'] == 'school'}
    n = len(items)
    def rate(values): return round(sum(bool(x) for x in values) / max(1, n), 3)
    return {
        'items': n,
        'major_preference_hit_rate': rate([c.get('majorId') in maj_ids or c.get('category') in cats for c in items]),
        'region_preference_hit_rate': rate([c.get('province') in provs or c.get('city') in cities for c in items]),
        'interest_match_score_0_100': round(sum((c.get('dimensions') or {}).get('assessment', 0) for c in items) / max(1, n), 2),
        'favorite_hit_rate': rate([c.get('id') in fav_rel or c.get('majorId') in fav_major or c.get('schoolId') in fav_school for c in items]),
        'school_diversity_ratio': round(len({c.get('schoolId') for c in items}) / max(1, n), 3),
        'risk_actual': preview.get('actual', {}), 'risk_missing': preview.get('missing', {}),
        'selection_violations': sum(c.get('year') != 2025 or c.get('track') != ('PHYSICS' if profile['firstSubject'] == '物理' else 'HISTORY') for c in items),
        'duplicate_items': n - len({c.get('id') for c in items}),
        'missing_total': sum(preview.get('missing', {}).values()),
        'candidate_count': preview.get('candidates', 0)
    }


def main():
    OUT.mkdir(parents=True, exist_ok=True); cleanup()
    c = connect(DB, True)
    with c.cursor() as q:
        q.execute("SELECT owner,profile_json,assessment_json FROM candidate_profile WHERE owner IN (%s,%s,%s,%s,%s)", tuple(PERSONAS))
        records = {r['owner']: r for r in q.fetchall()}
        favorites = {}
        histories = {}
        for p in PERSONAS:
            q.execute("SELECT object_type,object_id FROM user_favorite WHERE owner=%s", (p,))
            favorites[p] = [(r['object_type'], r['object_id']) for r in q.fetchall()]
            q.execute("SELECT event_json FROM user_search_history WHERE owner=%s ORDER BY id", (p,))
            histories[p] = [json.loads(r['event_json']) for r in q.fetchall()]
    for u in USERS:
        r = requests.post(BASE + '/signin', json={'username': u, 'password': PASSWORD, 'identify': '学生', 'sex': '男', 'phone': '', 'email': ''}, timeout=15)
        assert r.status_code == 200 and r.json()['code'] == 1, (u, r.text[:200])
    clients = {u: login(u) for u in USERS}
    results = []; raw = {}
    for persona in PERSONAS:
        base_profile = json.loads(records[persona]['profile_json'])
        assessment = json.loads(records[persona]['assessment_json'] or '{}')
        prefer = copy.deepcopy(base_profile.get('prefer', {}))
        core = {k: base_profile.get(k) for k in ['province', 'score', 'rank', 'firstSubject', 'secondarySubjects']}
        # A/B/C/D per persona in separate temp users, same core data and k=10.
        for group in ['A', 'B', 'C', 'D']:
            u = 'eval' + group.lower(); s = clients[u]
            # Go back to a known profile version each time (save gets current version from GET).
            current = call(s, 'GET', '/api/smart/profile')['profile']
            current.update(core)
            current['must'] = {}; current['exclude'] = {}
            current['prefer'] = prefer if group in 'BCD' else {}
            current['useFavorites'] = group == 'D'; current['useHistory'] = group == 'D'; current['useAssessment'] = group in 'CD'
            # assessment must exist for C/D and be applied before recruiting; can be sent regardless.
            if group in 'CD':
                call(s, 'POST', '/api/smart/assessment', {'answers': answers_for(assessment), 'demo': False})
                current = call(s, 'GET', '/api/smart/profile')['profile']
                current.update(core); current['must'] = {}; current['exclude'] = {}; current['prefer'] = prefer if group in 'BCD' else {}
                current['useFavorites'] = group == 'D'; current['useHistory'] = group == 'D'; current['useAssessment'] = True
            saved = call(s, 'PUT', '/api/smart/profile', current)
            profile = saved.get('profile', saved) if isinstance(saved, dict) else saved
            if group == 'D':
                for typ, oid in favorites[persona]:
                    call(s, 'POST', '/api/smart/favorites', {'type': typ, 'objectId': oid})
                for i, event in enumerate(histories[persona]):
                    call(s, 'POST', '/api/smart/history', {'requestKey': f'final_eval_{persona}_{i}', 'objects': event})
                favs = call(s, 'GET', '/api/smart/favorites')
            else:
                favs = []
            times = []
            for _ in range(3):
                preview, ms = measure(s, profile, 10); times.append(ms)
            m = metrics(preview, profile, favs); m.update({'persona': persona, 'group': group, 'elapsed_ms': round(sum(times) / len(times), 2)})
            results.append(m); raw[f'{persona}-{group}'] = {'preview': preview}
            print(persona, group, m['major_preference_hit_rate'], m['region_preference_hit_rate'], m['interest_match_score_0_100'], m['favorite_hit_rate'], m['school_diversity_ratio'], flush=True)
    (OUT / 'recommendation-evaluation.json').write_text(json.dumps({'k': 10, 'database': DB, 'note': 'Group A baseline; B + preferences; C + assessment; D + favorites/history. Interest score is algorithm dimension, not admission probability.', 'results': results}, ensure_ascii=False, indent=2), 'utf8')
    c.close(); cleanup()


if __name__ == '__main__':
    try: main()
    finally:
        try: cleanup()
        except Exception: pass
