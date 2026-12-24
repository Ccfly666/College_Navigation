"""Build a fixed 2025 corpus and its aligned BGE embeddings. No crawling at chat time."""
import argparse
import concurrent.futures
import hashlib
import json
import re
import unicodedata
from datetime import datetime, timezone
from pathlib import Path
from urllib.parse import urljoin, urlparse, urldefrag

import numpy as np
import onnxruntime as ort
import pymupdf
import requests
from bs4 import BeautifulSoup

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import ROOT, connect

DATA = ROOT / "data/agent_knowledge"
MODEL = ROOT / "data/models/bge-small-zh-v1.5"
MANIFEST = DATA / "sources.json"
MIGRATION = ROOT / "database/migration/V20261222_08__volunteer_agent.sql"
OFFICIAL_MOE = "https://www.moe.gov.cn/jyb_xwfb/xw_zt/moe_357/2025/2025_zt10/"
OFFICIAL_GZ = "https://gyzkzx.cn/lm_ptgk/node_3343_4.htm"
SELECTORS = ["article .content", "#vsb_content", ".wp_articlecontent", "#zoom", "#UCAP-CONTENT", "#content",
             ".TRS_Editor", ".article-content", ".detail-content", ".article_content", ".v_news_content",
             ".articleBody", "article", ".pages_content", "main"]

def fetch(url):
    response = requests.get(url, timeout=(8, 30), headers={"User-Agent": "CollegeNavigation-RAG/1.0 (public education sources)"})
    response.raise_for_status()
    if len(response.content) > 36_000_000:
        raise ValueError("source exceeds size limit")
    return response

def normalize(text):
    return re.sub(r"[\t\u00a0\u3000 ]+", " ", unicodedata.normalize("NFC", text)).strip()

def anchor_links(response):
    soup = BeautifulSoup(response.content, "html.parser")
    return [(normalize(a.get_text(" ", strip=True)), urldefrag(urljoin(response.url, a["href"]))[0]) for a in soup.find_all("a", href=True)]

def discover():
    found = []
    try:
        links = anchor_links(fetch(OFFICIAL_MOE))
        for title, url in links:
            if len(title) >= 9 and urlparse(url).hostname == "www.moe.gov.cn" and "/2025_zt10/" in url and re.search(r"/t2025\d+_\d+\.html", url) and ("/wd/" in url or re.search(r"招生|志愿|查分|录取",title)):
                found.append(dict(id="moe-" + url.rsplit("_",1)[-1].split(".")[0], title=title, url=url, province="",school="",category="填报问答",sourceType="教育部"))
        # The thematic landing page groups FAQ questions under category pages.
        topics = [u for t,u in links if "/2025_zt10/wd/" in u and u.endswith("/")][:8]
        for link in topics:
            try:
                for title,url in anchor_links(fetch(link)):
                    if len(title)>=9 and urlparse(url).hostname=="www.moe.gov.cn" and "/2025_zt10/wd/" in url and re.search(r"/t2025\d+_\d+\.html",url):
                        found.append(dict(id="moe-"+url.rsplit("_",1)[-1].split(".")[0],title=title,url=url,province="",school="",category="填报问答",sourceType="教育部"))
            except requests.RequestException:
                continue
    except requests.RequestException:
        pass
    try:
        for title,url in anchor_links(fetch(OFFICIAL_GZ)):
            if "2025" in url and urlparse(url).hostname in {"gyzkzx.cn","www.gyzkzx.cn"} and re.search(r"志愿|普通高校招生|录取",title):
                found.append(dict(id="gz-"+url.rsplit("_",1)[-1].split(".")[0],title=title,url=url,province="贵州",school="",category="招生政策",sourceType="贵阳市招考网"))
    except requests.RequestException:
        pass
    return found[:75]

def paragraph_text(section):
    for item in section.select("script, style, nav, header, footer, iframe, .share, .related, .breadcrumb"):
        item.decompose()
    out = []
    for line in section.get_text("\n", strip=True).splitlines():
        value = normalize(line)
        if value and not re.match(r"^(分享到|手机扫一扫|关闭窗口|打印本页|来源[:：]|责任编辑[:：]|点击量|本站声明)", value):
            out.append(value)
    return out

def extract(entry, response):
    if response.content[:4] == b"%PDF":
        pdf = pymupdf.open(stream=response.content, filetype="pdf")
        subtitle = entry.get("title") or entry["school"] + "2025年招生章程"
        if not entry["school"]:
            subtitle = entry.get("title") or entry["province"] + "2025年普通高校招生政策"
        lines = []
        for n,page in enumerate(pdf,1):
            lines.extend([f"第{n}页"] + [normalize(t) for t in page.get_text().splitlines() if normalize(t)])
        return subtitle, lines, "2025"
    soup = BeautifulSoup(response.content, "html.parser")
    headers = [normalize(h.get_text(" ",strip=True)) for h in soup.select("h1,h2,.arti_title,.article_title,.articleTitle,.title")]
    title = next((h for h in headers if 8 <= len(h) <= 160 and re.search(r"2025|高考|招生|志愿|录取",h)), None)
    if not title:
        title = entry.get("title") or normalize(soup.title.get_text(" ",strip=True) if soup.title else "")
    title = re.split(r"[_|｜]",title)[0].strip()
    if entry["school"] and ("2025" not in title or "章程" not in title):
        raise ValueError("page title does not verify a 2025 admissions charter")
    date = re.search(r"20\d\d[-/年]\d{1,2}[-/月]\d{1,2}",soup.get_text(" ",strip=True))
    when = date.group(0) if date else ("2025" if "2025" in response.url or "2025" in title else "")
    if not entry["school"] and not when.startswith("2025") and "2025" not in title:
        raise ValueError("2025 scope could not be verified")
    for selector in SELECTORS:
        target = soup.select_one(selector)
        if target and len(target.get_text(strip=True)) >= 125:
            lines = paragraph_text(target)
            if lines:
                return title, lines, when
    if soup.body:
        # Small publications sometimes use no semantic article container.
        blocks = [normalize(p.get_text(" ",strip=True)) for p in soup.find_all("p")]
        blocks = [b for b in blocks if len(b)>=18 and not re.search(r"版权|公众号|ICP备|技术支持|请您使用",b)]
        if blocks:
            return title, blocks, when
    raise ValueError("article body not found")

def source_doc(entry):
    url = entry["url"]
    response = fetch(url)
    if entry["school"] and (url.endswith("/") or re.search(r"(list|bkzn1|zszc)\.(htm|psp)$",url)):
        host = urlparse(response.url).hostname
        for title, link in anchor_links(response):
            if "2025" in title and "章程" in title and urlparse(link).hostname == host:
                response = fetch(link)
                break
    title,lines,published = extract(entry,response)
    body = "\n".join(lines)
    if len(body) < 110 or len(title) < 5:
        raise ValueError("insufficient article text")
    if entry["school"] and (entry["school"] not in body+title or "2025" not in body+title):
        raise ValueError("does not match intended school/year")
    return {**entry,"url":response.url,"title":title[:255],"content":body,"published_at":published[:24],
            "digest":hashlib.sha256(response.content).hexdigest()}

def fetch_model():
    manifest_file=DATA/"embedding-model.json"
    manifest=json.loads(manifest_file.read_text("utf8"))
    MODEL.mkdir(parents=True,exist_ok=True)
    for name, entry in manifest["files"].items():
        target=MODEL/name
        if target.is_file() and hashlib.sha256(target.read_bytes()).hexdigest()==entry["sha256"]:
            continue
        base=f"https://huggingface.co/{manifest['model']}/resolve/{manifest['revision']}"
        response=fetch(base+"/"+entry["upstream"])
        if hashlib.sha256(response.content).hexdigest()!=entry["sha256"]:
            raise ValueError("Unexpected digest: "+name)
        target.write_bytes(response.content)
    (MODEL/"manifest.json").write_bytes(manifest_file.read_bytes())

SECTION = re.compile(r"^(第[一二三四五六七八九十百〇零0-9]+[条章节页]|[一二三四五六七八九十]+、|[（(][一二三四五六七八九十]+[）)])")
def chunks(content):
    heading, buf = "正文", ""
    for line in content.splitlines():
        if SECTION.match(line):
            if buf.strip():
                yield heading, buf.strip()
            heading,buf = line[:90],""
        if len(buf)+len(line)>490 and buf:
            yield heading, buf.strip()
            buf=buf[-45:]+"\n"
        while len(line)>500:
            segment=line[:490]
            split=max(segment.rfind("。"),segment.rfind("；"))
            split=split+1 if split>=300 else 490
            yield heading,(buf+segment[:split]).strip()
            buf=""
            line=line[max(1,split-45):]
        buf += line+"\n"
    if buf.strip():
        yield heading,buf.strip()

def merged_chunks(content):
    pending = None
    for heading, part in chunks(content):
        if pending and len(pending[1])+len(part)<350:
            pending=(pending[0],pending[1]+"\n"+part)
        else:
            if pending:yield pending
            pending=(heading,part)
    if pending:yield pending

def tokenizer(vocab,text):
    words=[]
    word=[]
    for char in text:
        point=ord(char)
        category=unicodedata.category(char)
        if char.isspace() or category.startswith("Z"):
            if word:words.append("".join(word));word=[]
        elif point != 0xFFFD and category not in {"Cc","Cf"}:
            chinese=(0x4E00<=point<=0x9FFF or 0x3400<=point<=0x4DBF or 0x20000<=point<=0x2CEAF or 0xF900<=point<=0xFAFF)
            punctuation=(33<=point<=47 or 58<=point<=64 or 91<=point<=96 or 123<=point<=126 or category.startswith("P"))
            if chinese or punctuation:
                if word:words.append("".join(word));word=[]
                words.append(char)
            else:word.append(char)
    if word:words.append("".join(word))
    result=[vocab["[CLS]"]]
    for value in words:
        if len(result)>=511:break
        piece_ids=[]
        start=0
        if len(value)<=100:
            while start < len(value):
                for end in range(len(value), start, -1):
                    part=("" if start==0 else "##")+value[start:end]
                    if part in vocab:
                        piece_ids.append(vocab[part])
                        start=end
                        break
                else:
                    break
        if start != len(value):result.append(vocab["[UNK]"])
        else:result.extend(piece_ids[:511-len(result)])
    return result+[vocab["[SEP]"]]

def encoder():
    options = ort.SessionOptions()
    options.intra_op_num_threads = 3
    options.inter_op_num_threads = 1
    session = ort.InferenceSession(str(MODEL/"model.onnx"), options, providers=["CPUExecutionProvider"])
    vocab = {word:i for i,word in enumerate((MODEL/"vocab.txt").read_text("utf8").splitlines())}
    def embed(texts):
        encoded = [tokenizer(vocab,text) for text in texts]
        data = np.zeros((len(encoded),max(map(len,encoded))),dtype=np.int64)
        mask = np.zeros_like(data)
        for i,ids in enumerate(encoded):
            data[i,:len(ids)]=ids
            mask[i,:len(ids)]=1
        vecs=session.run(None,{"input_ids":data,"attention_mask":mask,"token_type_ids":np.zeros_like(data)})[0][:,0,:]
        vecs /= np.linalg.norm(vecs,axis=1,keepdims=True)
        return [vector.astype("<f4").tobytes() for vector in vecs]
    return embed

def main():
    parser=argparse.ArgumentParser()
    parser.add_argument("--database",default="college_navigation")
    parser.add_argument("--fetch",action="store_true")
    parser.add_argument("--fetch-model",action="store_true")
    parser.add_argument("--apply",action="store_true")
    args=parser.parse_args()
    if args.fetch_model:fetch_model()
    corpus_file=DATA/"corpus.jsonl"
    if args.fetch:
        entries=json.loads(MANIFEST.read_text("utf8"))+discover()
        entries=list({entry["url"]:entry for entry in reversed(entries)}.values())
        result,failed=[],[]
        previous={doc["id"]:doc for line in corpus_file.read_text("utf8").splitlines() if line.strip() for doc in [json.loads(line)]} if corpus_file.exists() else {}
        with concurrent.futures.ThreadPoolExecutor(max_workers=8) as workers:
            pending={workers.submit(source_doc,entry):entry for entry in entries[:115]}
            for future in concurrent.futures.as_completed(pending):
                try:result.append(future.result())
                except (requests.RequestException,ValueError,UnicodeError) as error:
                    failed.append({"id":pending[future]["id"],"url":pending[future]["url"],"reason":str(error)[:180]})
                    if pending[future]["id"] in previous:
                        result.append(previous[pending[future]["id"]])
        unique={doc["digest"]:doc for doc in sorted(result,key=lambda d:d["id"])}
        result=sorted(unique.values(),key=lambda d:d["id"])
        if not result:raise SystemExit("No usable official sources")
        corpus_file.write_text("".join(json.dumps(doc,ensure_ascii=False)+"\n" for doc in result),"utf8")
        (DATA/"collection-audit.json").write_text(json.dumps({"documents":len(result),"fetchedAt":datetime.now(timezone.utc).isoformat(),
            "failures":sorted(failed,key=lambda x:x["id"]),"sources":[{k:v for k,v in d.items() if k!="content"} for d in result]},ensure_ascii=False,indent=2),"utf8")
        print("Collected",len(result),"verified sources;",len(failed),"rejected (see audit)",flush=True)
    if not args.apply:return
    docs=[json.loads(line) for line in corpus_file.read_text("utf8").splitlines() if line.strip()]
    manifest=json.loads((MODEL/"manifest.json").read_text("utf8"))
    for name in ("model.onnx","vocab.txt"):
        assert hashlib.sha256((MODEL/name).read_bytes()).hexdigest()==manifest["files"][name]["sha256"]
    model="bge-small-zh-v1.5-int8:"+manifest["revision"]
    embed=encoder()
    parts=[]
    for doc in docs:
        parts.extend((f"{doc['id']}-{i+1}",doc["id"],heading[:120],text,doc["title"]) for i,(heading,text) in enumerate(merged_chunks(doc["content"])))
    chunk_file=DATA/"embedding-index.npz"
    text_keys=np.array([hashlib.sha256((p[0]+p[2]+p[3]+model).encode()).hexdigest() for p in parts])
    cache={}
    if chunk_file.exists():
        with np.load(chunk_file,allow_pickle=False) as previous:
            cache={k:v.astype("<f4").tobytes() for k,v in zip(previous["keys"],previous["vectors"])}
    absent=[i for i,key in enumerate(text_keys) if key not in cache]
    for start in range(0,len(absent),16):
        ids=absent[start:start+16]
        vectors=embed([parts[i][4]+" "+parts[i][2]+" "+parts[i][3] for i in ids])
        for i,vec in zip(ids,vectors):cache[text_keys[i]]=vec
        if start%160==0:print("Embedding",start+len(ids),"/",len(absent),flush=True)
    values=[cache[key] for key in text_keys]
    np.savez_compressed(chunk_file,keys=text_keys,vectors=np.array([np.frombuffer(v,dtype="<f4") for v in values]))
    db=connect(database=args.database)
    try:
        with db.cursor() as cursor:
            for statement in MIGRATION.read_text("utf8").split(";"):
                if statement.strip():cursor.execute(statement.strip())
            for doc in docs:
                cursor.execute("""INSERT INTO ai_knowledge_document(id,admission_year,province,school,category,title,source_url,source_type,published_at,content,source_digest)
                 VALUES(%s,2025,%s,%s,%s,%s,%s,%s,%s,%s,%s) ON DUPLICATE KEY UPDATE province=VALUES(province),school=VALUES(school),category=VALUES(category),
                 title=VALUES(title),source_url=VALUES(source_url),source_type=VALUES(source_type),published_at=VALUES(published_at),content=VALUES(content),source_digest=VALUES(source_digest)""",
                    (doc["id"],doc["province"],doc["school"],doc["category"],doc["title"],doc["url"],doc["sourceType"],doc["published_at"],doc["content"],doc["digest"]))
                cursor.execute("DELETE FROM ai_knowledge_chunk WHERE document_id=%s",(doc["id"],))
            cursor.executemany("INSERT INTO ai_knowledge_chunk(id,document_id,section_title,content,embedding_model,embedding) VALUES(%s,%s,%s,%s,%s,%s)",
                [(p[0],p[1],p[2],p[3],model,v) for p,v in zip(parts,values)])
        db.commit()
    finally:db.close()
    (DATA/"index-audit.json").write_text(json.dumps({"model":model,"documents":len(docs),"chunks":len(parts),"dimensions":512},indent=2),"utf8")
    print("Indexed",len(docs),"documents,",len(parts),"chunks in",args.database,flush=True)
if __name__=="__main__":main()

