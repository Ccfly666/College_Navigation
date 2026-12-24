"""Offline RAG retrieval evaluation on the fixed 2025 corpus. No model generation calls."""
import hashlib, json, math, re, sys, time
from pathlib import Path
import numpy as np
ROOT = Path(__file__).resolve().parents[2]
(ROOT / 'runtime' / 'output').mkdir(parents=True, exist_ok=True)
sys.path.insert(0, str(ROOT / 'scripts'))

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'knowledge'))
import build_agent_knowledge as build

CORPUS = ROOT / 'data/agent_knowledge/corpus.jsonl'
AUDIT = ROOT / 'data/agent_knowledge/index-audit.json'
INDEX = ROOT / 'data/agent_knowledge/embedding-index.npz'
OUT = ROOT / 'runtime/output/final-audit-20261224'
OUT.mkdir(parents=True, exist_ok=True)

# (question, ground-truth document id). Evidence labels fixed from source documents, not tuned to retrieval output.
QUESTIONS = [
 ('贵州省2025年普通类本科批可以填多少个志愿？', 'gz-rules'),
 ('贵州省2025年普通类高职专科批可以填多少个志愿？', 'gz-rules'),
 ('贵州省2025年普通类本科提前批C段设置多少个专业类平行志愿？', 'gz-rules'),
 ('贵州省2025年普通高职专科录取控制分数线是多少？', 'gz-score'),
 ('贵州省2025年高考志愿填报时间是什么时候？', 'gz-time'),
 ('四川省2025年每个本科院校专业组可填报几个专业志愿？', 'sc-'),
 ('四川省2025年普通本科B段可以报多少个院校专业组？', 'sc-'),
 ('重庆市2025年普通类平行志愿以什么为单位填报？', 'cq-'),
 ('教育部2025年官方问答如何避免出现无效志愿？', 'moe-invalid'),
 ('教育部2025年考后如何查分及获取志愿填报服务？', 'moe-service'),
 ('贵州省2025年艺术类本科批B段设置多少个志愿？', 'gz-rules'),
 ('贵州省2025年体育类本科批设置多少个志愿？', 'gz-rules'),
 ('贵州省2025年高考普通类同分考生如何排序？', 'gz-rules'),
 ('贵州省2025年地方专项计划报考需要什么条件？', 'gz-rules'),
 ('贵州大学2025年中外合作办学专业对外语成绩有什么要求？', 'guizhou-university'),
 ('贵州医科大学2025年招生对色觉和体检有什么要求？', 'gmc'),
 ('电子科技大学2025年本科招生专业志愿有没有级差？', 'uestc'),
 ('重庆大学2025年同时符合多项加分条件时加分上限是多少？', 'cqu'),
 ('北京邮电大学2025年招生章程对专业调剂如何规定？', 'bupt'),
 ('西南财经大学2025年金融学国际化创新实验班对非英语考生有什么要求？', 'swufe'),
 ('海南大学2025年中外合作办学酒店管理专业外语单科条件是什么？', 'hainanu'),
 ('湖南大学2025年本科招生体检按什么规范执行？', 'hnu'),
 ('重庆邮电大学2025年招生章程有哪些录取规则？', 'cqupt'),
 ('重庆医科大学2025年本科招生章程有哪些要求？', 'cqmu'),
 ('广西大学2025年本科招生章程的录取规则是什么？', 'gxu'),
 ('广西师范大学2025年全日制普通本科招生章程有哪些要求？', 'gxnu'),
 ('云南大学2025年本科招生章程有哪些录取规定？', 'ynu'),
 ('武汉理工大学2025年普通本科招生章程有哪些规定？', 'whut'),
 ('贵州财经大学2025年普通本科招生章程有哪些内容？', 'gufe'),
 ('北京外国语大学2025年本科招生章程有哪些报考要求？', 'bfsu'),
]


def tokenize(text):
    out = {}
    for word in re.split(r'[^\w]+|_+', text.lower()):
        if not word: continue
        if re.fullmatch(r'[a-z0-9]+', word):
            out[word] = out.get(word, 0) + 1
        else:
            cps = list(word)
            for i, c in enumerate(cps):
                out[c] = out.get(c, 0) + 1
                if i + 1 < len(cps):
                    bg = c + cps[i + 1]; out[bg] = out.get(bg, 0) + 1
    return out


def load_chunks():
    docs = [json.loads(l) for l in CORPUS.read_text('utf8').splitlines() if l.strip()]
    model = json.loads(AUDIT.read_text('utf8'))['model']
    data = np.load(INDEX, allow_pickle=False)
    cache = {k.decode() if isinstance(k, bytes) else str(k): v for k, v in zip(data['keys'], data['vectors'])}
    chunks = []
    for d in docs:
        for i, (heading, text) in enumerate(build.merged_chunks(d['content'])):
            cid = f"{d['id']}-{i+1}"
            key = hashlib.sha256((cid + heading[:120] + text + model).encode()).hexdigest()
            vec = cache.get(key)
            if vec is None: continue
            source = {'id': cid, 'title': d['title'], 'section': heading, 'content': text, 'province': d['province'],
                      'school': d['school'], 'year': 2025, 'sourceUrl': d['url']}
            toks = tokenize(d['title'] + ' ' + heading + ' ' + text)
            chunks.append({'doc': d['id'], 'source': source, 'tokens': toks, 'length': sum(toks.values()), 'vector': vec})
    assert len(chunks) == len(data['keys']), (len(chunks), len(data['keys']))
    return chunks, model


def retrieve(method, q, chunks, qvec):
    terms = tokenize(q); n = len(chunks)
    avg = sum(c['length'] for c in chunks) / max(1, n)
    df = {}
    for c in chunks:
        for t in terms:
            if t in c['tokens']: df[t] = df.get(t, 0) + 1
    lexical = {}
    for c in chunks:
        rank = 0.0
        for t in terms:
            f = c['tokens'].get(t, 0)
            if not f: continue
            w = math.log(1 + (n - df[t] + .5) / (df[t] + .5))
            rank += w * f * 2.2 / (f + 1.2 * (.25 + .75 * c['length'] / max(avg, 1)))
        if rank > 0: lexical[c['source']['id']] = rank
    semantic = {}
    if qvec is not None:
        for c in chunks:
            v = c['vector']
            cosine = float(np.dot(v, qvec))
            if cosine >= .52: semantic[c['source']['id']] = cosine
    if method == 'bm25': raw = lexical
    elif method == 'bge': raw = semantic
    else:
        raw = {}
        for weighted, weight in [(lexical, 1.2), (semantic, 1.0)]:
            ordered = sorted(weighted.items(), key=lambda kv: (-kv[1], kv[0]))
            for i, (cid, _) in enumerate(ordered[:30]):
                raw[cid] = raw.get(cid, 0.0) + weight / (60 + i + 1)
    if method in ('rrf', 'full'):
        # policyWeight in KnowledgeSearch for global mode: penalize special categories if not asked, boost rules docs.
        def weight(c):
            t = c['source']['title']; x = 1.0
            if '征集志愿' in t and '征集' not in q: x = .55
            if '体育类' in t and '体育' not in q: x = .65
            if '艺术类' in t and '艺术' not in q: x = .65
            if re.search(r'规定|实施办法|实施方案|控制分数线', t): x = 1.16
            return x
        byid = {c['source']['id']: c for c in chunks}
        raw = {cid: val * weight(byid[cid]) for cid, val in raw.items()}
        if method == 'full':
            # Same explicit-quota rule as the Java implementation (batch + ordinary/art/sports scope).
            if re.search(r'(?:多少|几个|几项|多少组|填几个|最多|能填几|可填几).{0,14}志愿|志愿.{0,12}(?:数量|上限|多少|几个|个数)', q):
                def norm_b(s): return re.sub(r'[（(）)\s]', '', s).replace('批次', '批')
                def batch_key(b): return re.sub(r'^高职(?:专科)?', '专科', b)
                bm = re.search(r'(?:高职(?:专科)?|专科|本科)(?:提前)?批', norm_b(q))
                batch = batch_key(bm.group()) if bm else None
                qclean = norm_b(q)
                if len(re.findall(r'(?:高职(?:专科)?|专科|本科)(?:提前)?批', qclean)) > 1: batch = None
                if batch:
                    expected = '体育类' if '体育' in q else ('艺术类' if '艺术' in q else '普通类')
                    boost = {}
                    for c in chunks:
                        src = c['source']; title = src['title']; section = src['section']
                        if (('征集' in title) != ('征集' in q)): continue
                        scope = None
                        for label in ['普通类', '艺术类', '体育类']:
                            if title.startswith(label): scope = label
                        for rawline in [section] + src['content'].splitlines():
                            stripped = rawline.strip()
                            for label in ['普通类', '艺术类', '体育类']:
                                if stripped.startswith(label) or re.match(r'^[（(][一二三四五六七八九十]+[）)]\s*' + label, stripped): scope = label
                            if batch and re.match(r'(?:[0-9]+[.、]\s*)?(' + re.escape(batch[:2]) + r'.*?批)', norm_b(rawline)):
                                # Match clause by normalized batch prefix and quota wording.
                                nb = norm_b(rawline)
                                if (batch == '专科批' and ('专科批' in nb or '高职（专科）批' in rawline or '高职(专科)批' in rawline) or batch in nb) and re.search(r'(?:设置|设有|可(?:以)?填报|可(?:以)?填|最多可填报)\s*[0-9一二三四五六七八九十百]+\s*(?:个|组|项).{0,18}志愿', rawline):
                                    if scope == expected or (scope is None and expected == '普通类'):
                                        boost[src['id']] = max(boost.get(src['id'], 0), 2.0)
                    if boost:
                        # fuse quota scores with weight 2, then normalise retriever-only view
                        ordered = sorted(boost.items(), key=lambda kv: (-kv[1], kv[0]))
                        for i, (cid, _) in enumerate(ordered[:30]):
                            raw[cid] = raw.get(cid, 0.0) + 2 / (60 + i + 1)
    ordered = sorted(raw.items(), key=lambda kv: (-kv[1], kv[0]))
    # Per-document cap 2, final top 6 (matching KnowledgeSearch).
    out = []; per = {}
    for cid, score in ordered:
        doc = re.sub(r'-[0-9]+$', '', cid)
        if per.get(doc, 0) >= 2: continue
        out.append((doc, score)); per[doc] = per.get(doc, 0) + 1
        if len(out) == 6: break
    return out


def main():
    chunks, model = load_chunks(); embed = build.encoder()
    # Pre-encode all 30 query vectors once.
    manifest = json.loads((build.MODEL / 'manifest.json').read_text('utf8'))
    prefix = manifest.get('queryPrefix', '为这个句子生成表示以用于检索相关文章：')
    qvecs = []
    for q, _ in QUESTIONS:
        vecs = embed([prefix + q]); qvecs.append(np.frombuffer(vecs[0], dtype='<f4'))
    results = {m: {'r3': 0, 'r5': 0, 'mrr': 0.0, 'latency_ms': []} for m in ['bm25', 'bge', 'rrf', 'full']}
    details = []
    for (q, truth), qv in zip(QUESTIONS, qvecs):
        row = {'question': q, 'evidence': truth, 'methods': {}}
        for m in results:
            t = time.perf_counter(); ranked = retrieve(m, q, chunks, qv); ms = (time.perf_counter() - t) * 1000
            docs = [x[0] for x in ranked]
            matches = (lambda d: d.startswith(truth)) if truth.endswith('-') else (lambda d: d == truth)
            rank = next((i + 1 for i, d in enumerate(docs) if matches(d)), None)
            r = results[m]; r['r3'] += int(rank is not None and rank <= 3); r['r5'] += int(rank is not None and rank <= 5)
            r['mrr'] += (1 / rank if rank else 0); r['latency_ms'].append(ms)
            row['methods'][m] = {'rank': rank, 'top3_docs': docs[:3]}
        details.append(row)
    summary = {}
    for m, r in results.items():
        lat = sorted(r['latency_ms']); n = len(lat)
        summary[m] = {'recall_at_3': round(r['r3'] / n, 3), 'recall_at_5': round(r['r5'] / n, 3), 'mrr': round(r['mrr'] / n, 3),
                      'avg_latency_ms': round(sum(lat) / n, 2), 'p95_latency_ms': round(lat[max(0, math.ceil(.95 * n) - 1)], 2)}
    payload = {'corpus_documents': len({c['doc'] for c in chunks}), 'chunks': len(chunks), 'model': model,
               'questions': len(QUESTIONS), 'scope': 'Global 2025 corpus; no LLM answer generation; doc-level evidence rank; BM25/BGE/RRF/full rule re-created in Python from same corpus and embeddings; full Java parity should be treated as an approximation, not API measurement.',
               'summary': summary, 'details': details}
    (OUT / 'rag-evaluation.json').write_text(json.dumps(payload, ensure_ascii=False, indent=2), 'utf8')
    print(json.dumps(summary, ensure_ascii=False, indent=2))


if __name__ == '__main__':
    main()
