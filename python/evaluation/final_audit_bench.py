"""Final-audit HTTP benchmark against the isolated staging app. Reports actual samples only."""
import argparse, concurrent.futures, hashlib, json, math, os, re, statistics, threading, time
from pathlib import Path
import requests

ROOT = Path(__file__).resolve().parents[2]
(ROOT / 'runtime' / 'output').mkdir(parents=True, exist_ok=True)
OUT = ROOT / 'runtime/output/final-audit-20261224'
OUT.mkdir(parents=True, exist_ok=True)
PASSWORD = re.search(r'^\| demo_med \| ([^|]+) \|', (ROOT / 'runtime/config/demo-accounts.md').read_text('utf8'), re.M)[1].strip()


def stat(samples, errors, wrong, elapsed, statuses):
    a = sorted(samples)
    n = len(a)
    if not n:
        return {'requests': 0, 'error_rate': 1.0, 'http_errors': errors}
    def pct(p):
        return a[max(0, math.ceil(p * n) - 1)]
    return {
        'requests': n, 'duration_s': round(elapsed, 3), 'qps': round(n / elapsed, 1),
        'mean_ms': round(statistics.mean(a), 2), 'p50_ms': round(statistics.median(a), 2),
        'p95_ms': round(pct(.95), 2), 'p99_ms': round(pct(.99), 2), 'max_ms': round(a[-1], 2),
        'http_errors': errors, 'wrong_payloads': wrong, 'error_rate': round((errors + wrong) / n, 5),
        'http_statuses': {str(k): v for k, v in sorted(statuses.items())},
    }


def bench(base, name, path, method, body, token=None, levels=(10, 50, 100), repeats=2, duration=2.0):
    def make_session():
        s = requests.Session()
        if token:
            s.headers['Authorization'] = 'Bearer ' + token
        return s
    warm = make_session()
    r = warm.request(method, base + path, json=body, timeout=20)
    r.raise_for_status()
    expected = hashlib.sha256(r.content).hexdigest() if name != 'login' else None
    warm.close()
    results = []
    for workers in levels:
        for rep in range(repeats):
            barrier = threading.Barrier(workers)
            end = [0.0]
            def worker(_):
                s = make_session(); samples = []; errors = 0; wrong = 0; statuses = {}
                barrier.wait()
                while time.perf_counter() < end[0]:
                    started = time.perf_counter()
                    try:
                        response = s.request(method, base + path, json=body, timeout=20)
                        code = response.status_code
                        statuses[code] = statuses.get(code, 0) + 1
                        if code != 200:
                            errors += 1
                        elif name == 'login' and response.json().get('code') != 1:
                            wrong += 1
                        elif expected and hashlib.sha256(response.content).hexdigest() != expected:
                            wrong += 1
                    except requests.RequestException:
                        errors += 1
                    samples.append((time.perf_counter() - started) * 1000)
                s.close()
                return samples, errors, wrong, statuses
            started = time.perf_counter(); end[0] = started + duration
            with concurrent.futures.ThreadPoolExecutor(max_workers=workers) as pool:
                parts = list(pool.map(worker, range(workers)))
            elapsed = time.perf_counter() - started
            samples = [v for p in parts for v in p[0]]
            errors = sum(p[1] for p in parts); wrong = sum(p[2] for p in parts)
            statuses = {}
            for p in parts:
                for k, v in p[3].items(): statuses[k] = statuses.get(k, 0) + v
            results.append({'endpoint': name, 'path': path, 'workers': workers, 'repeat': rep + 1,
                            'duration_requested_s': duration, **stat(samples, errors, wrong, elapsed, statuses)})
    return {'endpoint': name, 'path': path, 'results': results}


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--base', default='http://127.0.0.1:18096')
    p.add_argument('--mode', choices=['all', 'cache-compare'], default='all')
    p.add_argument('--levels', type=int, nargs='+', default=[10, 50, 100])
    p.add_argument('--duration', type=float, default=2.0)
    p.add_argument('--repeats', type=int, default=2)
    p.add_argument('--only', default='')
    a = p.parse_args()
    OUT.mkdir(parents=True, exist_ok=True)
    s = requests.Session()
    login = s.post(a.base + '/identify', json={'username': 'demo_med', 'password': PASSWORD}, timeout=15)
    login.raise_for_status(); token = login.json()['data']['token']
    s.headers['Authorization'] = 'Bearer ' + token
    profile = s.get(a.base + '/api/smart/profile', timeout=10).json()['data']['profile']
    nav = {'score_province': '河北', 'examMode': '3+1+2', 'firstSubject': '物理', 'secondarySubjects': ['化学', '生物'],
           'score': 600, 'dataYear': 2025, 'school_province': '全部', 'school_level': '全部',
           'pageNum': 1, 'pageSize': 10, 'sort': 'scoreAsc'}
    if a.mode == 'cache-compare':
        endpoints = [('volunteer_navigation', '/start_select', 'POST', nav)]
    else:
        endpoints = [
            ('login', '/identify', 'POST', {'username': 'demo_med', 'password': PASSWORD}),
            ('school_query', '/start_select', 'POST', nav),
            ('catalog_schools', '/api/catalog/schools', 'POST', {'pageNum': 1, 'pageSize': 10}),
            ('smart_recommend_preview', '/api/smart/preview', 'POST',
             {'k': 10, 'strategy': 'COMPOSITE', 'risk': 'BALANCED', 'schoolCap': 3,
              'profileVersion': profile['version'], 'items': [], 'excluded': []}),
            ('agent_status', '/api/agent/status', 'GET', None),
            ('agent_sessions', '/api/agent/sessions', 'GET', None),
        ]
    report = {'base': a.base, 'levels': a.levels, 'duration_per_worker_loop_s': a.duration, 'repeats': a.repeats,
              'note': 'Closed-loop local clients; includes client overhead; not a production capacity claim.'}
    results = []
    for name, path, method, body in endpoints:
        if a.only and name != a.only:
            continue
        auth = None if name == 'login' else token
        r = bench(a.base, name, path, method, body, auth, a.levels, a.repeats, a.duration)
        results.extend(r['results'])
        print(name, 'done', flush=True)
    report['results'] = results
    tag = 'cache-on' if '18096' in a.base else 'cache-off'
    out = OUT / (('http-' + tag + '.json') if a.mode == 'cache-compare' else ('http-benchmark-login.json' if a.only else 'http-benchmark.json'))
    out.write_text(json.dumps(report, ensure_ascii=False, indent=2), 'utf8')
    for r in results:
        if r['repeat'] == 1:
            print(r['endpoint'], r['workers'], r['qps'], r['p50_ms'], r['p95_ms'], r['p99_ms'], r['error_rate'], flush=True)


if __name__ == '__main__':
    main()
