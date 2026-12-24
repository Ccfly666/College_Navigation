"""Measure real GLM SSE timing decomposition (first tool, first token, tool elapsed, total)."""
import json, re, sys, time
from pathlib import Path
from uuid import uuid4
import requests
ROOT = Path(__file__).resolve().parents[2]; OUT = ROOT / 'runtime/output/final-audit-20261224'
(ROOT / 'runtime' / 'output').mkdir(parents=True, exist_ok=True)
BASE = 'http://127.0.0.1:18096'
PW = re.search(r'^\| demo_med \| ([^|]+) \|', (ROOT / 'runtime/config/demo-accounts.md').read_text('utf8'), re.M)[1].strip()

def ask(s, sid, q):
    started = time.perf_counter(); first_tool = first_delta = None; trace = []; answer = ''; err = ''
    with s.post(f'{BASE}/api/agent/sessions/{sid}/ask', json={'content': q, 'requestId': str(uuid4())}, stream=True, timeout=90) as r:
        r.raise_for_status()
        buf = b''
        for chunk in r.iter_content(chunk_size=None):
            buf += chunk
            while b'\n\n' in buf:
                raw, buf = buf.split(b'\n\n', 1)
                text = raw.decode('utf8', 'replace')
                event = (re.search(r'^event:(.+)$', text, re.M) or [None, 'message'])[1].strip()
                data = '\n'.join(line[5:].strip() for line in text.splitlines() if line.startswith('data:'))
                if not data: continue
                obj = json.loads(data); now = round(time.perf_counter() - started, 3)
                if event == 'tool' and obj.get('status') != 'running':
                    trace.append({'tool': obj.get('tool'), 'status': obj.get('status'), 'elapsed_ms': obj.get('elapsedMs'), 'at_s': now})
                    if first_tool is None: first_tool = now
                elif event == 'delta' and first_delta is None:
                    first_delta = now
                elif event == 'delta':
                    answer += obj.get('text', '')
                elif event == 'error':
                    err = obj.get('code', 'error')
                elif event == 'done':
                    answer = obj['messages'][-1]['content']
    return {'question': q, 'first_tool_s': first_tool, 'first_delta_s': first_delta, 'total_s': round(time.perf_counter() - started, 3),
            'tools': trace, 'error': err, 'answer_chars': len(answer)}

s = requests.Session(); r = s.post(BASE + '/identify', json={'username': 'demo_med', 'password': PW}, timeout=10); r.raise_for_status()
s.headers['Authorization'] = 'Bearer ' + r.json()['data']['token']
sid = s.post(BASE + '/api/agent/sessions', timeout=10).json()['data']['id']
try:
    one = ask(s, sid, '贵州省 2025 年普通类本科批可以填多少个志愿？')
    two = ask(s, sid, '按我的档案生成6项志愿，优先临床医学，只生成预览。')
    (OUT / 'agent-timing.json').write_text(json.dumps({'model': 'glm-4-flash-250414', 'cases': [one, two]}, ensure_ascii=False, indent=2), 'utf8')
    print(json.dumps([{k: v for k, v in x.items() if k != 'answer_chars'} for x in [one, two]], ensure_ascii=False, indent=2))
finally:
    s.delete(f'{BASE}/api/agent/sessions/{sid}')
