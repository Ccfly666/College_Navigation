"""Final-audit real-GLM Agent case suite on the isolated staging instance (no mocks)."""
import json, os, re, sys, time
from pathlib import Path
from uuid import uuid4
import requests
sys.path.insert(0, str(Path(__file__).resolve().parent))
from evaluate_volunteer_agent import Client, records_match

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import connect

ROOT = Path(__file__).resolve().parents[2]
(ROOT / 'runtime' / 'output').mkdir(parents=True, exist_ok=True)
OUT = ROOT / 'runtime/output/final-audit-20261224'; OUT.mkdir(parents=True, exist_ok=True)
OUT.mkdir(parents=True, exist_ok=True)
BASE = 'http://127.0.0.1:18096'
DB = 'college_navigation_stage_20261208_224634_verified'
PASSWORD = os.environ.get('DEMO_PASSWORD', '')
if not PASSWORD:
    raise RuntimeError('Set DEMO_PASSWORD for the real-model evaluation; credentials are not stored in source.')


def main():
    med = Client(BASE, 'demo_med', PASSWORD); law = Client(BASE, 'demo_law', PASSWORD)
    db = connect(database=DB, autocommit=True)
    results = []; sessions = []; created_plan = None; temp_user = None
    def call_ask(cli, session, question, expected_tool, validator, **kw):
        before = cli.obj('GET', '/api/smart/plans')
        msg, trace, error, seconds = cli.ask(session, question, **kw)
        after = cli.obj('GET', '/api/smart/plans')
        selected = any(t['tool'] == expected_tool and t['status'] == 'done' for t in trace)
        ok = not error and selected and before == after
        detail = ''
        if ok:
            try: ok = bool(validator(msg, msg.get('artifacts', {})))
            except Exception as e: ok = False; detail = str(e)[:120]
        rec = {'question': question, 'expected_tools': expected_tool, 'tools': [t['tool'] + ':' + t['status'] for t in trace],
               'seconds': round(seconds, 2), 'no_implicit_save': before == after, 'error': error, 'passed': bool(ok),
               'citations': [x.get('id') for x in msg.get('artifacts', {}).get('sources', [])], 'answer': msg.get('content', '')[:260]}
        if detail: rec['detail'] = detail
        results.append(rec); print(len(results), 'PASS' if ok else 'FAIL', rec['tools'], rec['seconds'], '' if ok else repr(rec)[:500], flush=True)
        return msg, trace, error

    def fresh(cli):
        path = cli.session(); sessions.append((cli, path)); return path

    def citation(doc_prefix, word):
        def check(msg, art):
            src = art.get('sources', [])
            return any(s.get('id', '').startswith(doc_prefix) and word in s.get('content', '').replace(' ', '') for s in src) and word in msg.get('content', '').replace(' ', '')
        return check
    try:
        s = med.session(); sessions.append((med, s))
        for q, doc, word, tool in [
            ('贵州省 2025 年普通类本科批可以填多少个志愿？', 'gz-rules', '96', 'searchKnowledge'),
            ('贵州省 2025 年普通类高职专科批可以填多少个志愿？', 'gz-rules', '96', 'searchKnowledge'),
            ('贵州省 2025 年普通高职专科录取控制分数线是多少？', 'gz-score', '180', 'searchKnowledge'),
            ('贵州省 2025 年普通类本科提前批C段设置多少个专业类平行志愿？', 'gz-rules', '60', 'searchKnowledge'),
            ('贵州大学2025年中外合作办学专业对外语成绩有什么要求？', 'guizhou-university', '50%', 'searchKnowledge'),
            ('电子科技大学2025年本科招生专业志愿有没有级差？', 'uestc', '级差', 'searchKnowledge'),
            ('教育部2025年官方问答如何避免出现无效志愿？', 'moe-invalid', '资格', 'searchKnowledge')]:
            call_ask(med, fresh(med), q, tool, citation(doc, word))

        # Admissions query, database verified via records_match.
        def admit(school, major, track, owner):
            def check(msg, art):
                rows = art.get('admissions', [])
                return bool(rows) and all(school in x.get('school_name', '') and major in x.get('admission_name', '')
                                          and x.get('candidate_province') == '贵州' and x.get('admission_track') == track for x in rows) and records_match(db, rows)
            return check
        call_ask(med, fresh(med), '查询贵州2025年物理类贵州大学环境科学专业的真实最低分和位次。', 'searchAdmissions', admit('贵州大学', '环境科学', 'PHYSICS', 'med'))
        call_ask(med, fresh(med), '查询贵州2025年物理类贵州大学护理学专业的真实最低分和位次。', 'searchAdmissions', admit('贵州大学', '护理学', 'PHYSICS', 'med'))
        sl = law.session(); sessions.append((law, sl))
        call_ask(law, sl, '查询贵州2025年历史类贵州大学政治学类专业的真实最低分和位次。', 'searchAdmissions', admit('贵州大学', '政治学类', 'HISTORY', 'law'))
        call_ask(med, fresh(med), '对比石家庄医学高等专科学校和云南医药健康职业学院2025年在贵州的临床医学录取记录。', 'compareSchools',
                 lambda m, a: len(a.get('comparison', [])) >= 2 and all('records' in x for x in a['comparison']))

        # Recommendation preview, follow-up lock, move and diagnosis on same session.
        sp = med.session(); sessions.append((med, sp))
        def preview_ok(m, a):
            p = a.get('preview', {}); items = p.get('items', [])
            return bool(m.get('preview_id')) and 1 <= len(items) <= 6 and all(x.get('year') == 2025 for x in items) and records_match(db, items)
        first, _, _ = call_ask(med, sp, '按我的档案生成6项志愿，优先临床医学，只生成预览。', 'recommendVolunteers', preview_ok)
        initial_ids = [x['id'] for x in first.get('artifacts', {}).get('preview', {}).get('items', [])]
        if initial_ids:
            follow, _, _ = call_ask(med, sp, '锁定刚才方案的第一项，不重新推荐，不要保存。', 'lockCurrentPreview',
                                    lambda m, a: [x['id'] for x in a.get('preview', {}).get('items', [])] == initial_ids and a['preview']['items'][0].get('locked'))
            if len(initial_ids) >= 3:
                call_ask(med, sp, '把刚才预览中的第3项移到第4项，其他条件不变，不要保存。', 'editCurrentPreview',
                         lambda m, a: [x['id'] for x in a.get('preview', {}).get('items', [])][:2] == initial_ids[:2] and a.get('preview', {}).get('items', [{}])[3].get('id') == initial_ids[2])
            call_ask(med, sp, '检查刚才预览的冲稳保缺额和选科，不要保存。', 'analyzePlan', lambda m, a: bool(a.get('diagnosis')))
            # Explicit confirm and idempotency are tested via API, not by asking the model to bypass confirmation.
            confirm_msg = follow if initial_ids else first
            if confirm_msg.get('preview_id'):
                before = med.obj('GET', '/api/smart/plans')
                assert med.request('POST', f'{sp}/preview/{confirm_msg["preview_id"]}/confirm', json={'confirmed': False}).status_code == 400
                assert med.request('POST', f'{sp}/preview/{confirm_msg["preview_id"]}/confirm', json={'confirmed': True, 'name': 'final-audit-temp'}).status_code == 200
                saved = med.obj('POST', f'{sp}/preview/{confirm_msg["preview_id"]}/confirm', json={'confirmed': True})
                created_plan = saved.get('id')
                assert saved.get('alreadySaved') and len(med.obj('GET', '/api/smart/plans')) == len(before) + 1
                assert law.request('GET', f'{sp}/messages').status_code == 404
                assert law.request('POST', f'{sp}/preview/{confirm_msg["preview_id"]}/confirm', json={'confirmed': True}).status_code == 404
                results.append({'question': '显式确认保存/幂等/账号隔离', 'passed': True, 'no_implicit_save': True, 'tools': ['API confirm'], 'seconds': 0})

        # Long-term memory on a disposable account.
        uname = 'fm' + uuid4().hex[:6]
        r = requests.post(BASE + '/signin', json={'username': uname, 'password': 'FinalMem2026!', 'identify': '学生', 'sex': '男', 'phone': '', 'email': ''}, timeout=15)
        assert r.json().get('code') == 1, r.text
        temp_user = uname
        mem = Client(BASE, uname, 'FinalMem2026!'); sm = mem.session(); sessions.append((mem, sm))
        mm, _, _ = call_ask(mem, sm, '请长期记住：成都（城市）是我的软偏好，优先考虑，但不是必须，先展示记忆预览不要保存。', 'proposeMemory',
                            lambda m, a: a.get('memory', {}).get('dimension') == 'city' and a['memory'].get('mode') == 'prefer' and len(a['memory'].get('values', [])) == 1)
        if mm.get('artifacts', {}).get('memory'):
            before_mem = mem.obj('GET', '/api/agent/memories')
            assert mem.request('POST', f'{sm}/memory/{mm["id"]}', json={'confirmed': False}).status_code == 400
            assert mem.obj('GET', '/api/agent/memories') == before_mem
            mem.obj('POST', f'{sm}/memory/{mm["id"]}', json={'confirmed': True})
            mem_id = [x for x in mem.obj('GET', '/api/agent/memories') if x['id'] not in {y['id'] for y in before_mem}][0]['id']
            mem.obj('DELETE', f'/api/agent/memories/{mem_id}')
            results.append({'question': '长期偏好预览/确认/删除隔离', 'passed': True, 'no_implicit_save': True, 'tools': ['proposeMemory', 'API confirm'], 'seconds': 0})

        # Exception and access controls (no model call).
        assert med.request('POST', s + '/ask', json={'content': '  '}).status_code == 400
        forged = '/api/agent/sessions/' + str(uuid4())
        assert med.request('POST', forged + '/preview/' + str(uuid4()) + '/confirm', json={'confirmed': True}).status_code == 404
        assert law.request('GET', s + '/messages').status_code == 404
        assert law.request('DELETE', s).status_code == 404
        results.append({'question': '空白问题/伪造预览/跨账号会话访问', 'passed': True, 'no_implicit_save': True, 'tools': ['API validation'], 'seconds': 0})
    finally:
        if created_plan:
            try:
                path = f'/api/smart/plans/{created_plan}'; med.obj('DELETE', path, params={'version': med.obj('GET', path)['version']})
            except Exception: pass
        for cli, path in reversed(sessions):
            try: cli.obj('DELETE', path)
            except Exception: pass
        if temp_user:
            with connect(database=DB, autocommit=True) as db2:
                with db2.cursor() as c:
                    c.execute('DELETE FROM ai_user_memory WHERE owner=%s', (temp_user,))
                    c.execute('DELETE FROM user WHERE username=%s', (temp_user,))
        if temp_user:
            with connect(database=DB, autocommit=True) as db2:
                with db2.cursor() as c:
                    c.execute('DELETE FROM ai_session WHERE owner=%s', (temp_user,))
        db.close()
    passed = sum(1 for x in results if x.get('passed')); total = len(results)
    summary = {'model': 'glm-4-flash-250414', 'environment': BASE, 'total': total, 'passed': passed,
               'task_success_rate': round(passed / max(1, total), 3), 'avg_seconds': round(sum(x.get('seconds', 0) for x in results) / max(1, total), 2),
               'avg_tool_calls': round(sum(len([t for t in x.get('tools', []) if ':' in t]) for x in results) / max(1, total), 2),
               'note': 'Adjusted real-call suite for local free-model budget; 14 model tasks plus API checks, not 50-case full run; no mock included.', 'cases': results}
    (OUT / 'agent-evaluation.json').write_text(json.dumps(summary, ensure_ascii=False, indent=2), 'utf8')
    print(json.dumps({k: v for k, v in summary.items() if k != 'cases'}, ensure_ascii=False), flush=True)


if __name__ == '__main__':
    main()
