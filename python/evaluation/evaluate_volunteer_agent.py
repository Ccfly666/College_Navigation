"""Run the 50-case live cloud Agent evaluation against the isolated demo instance."""
import argparse
from collections import Counter
from getpass import getpass
import json
import os
import re
import time
from uuid import uuid4

import requests

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import ROOT, connect

GZ = "贵州2025年普通类"
POLICY = [
    (GZ+"本科批最多能填几个志愿？", "gz-rules", "96"),
    (GZ+"高职专科批最多能填几个志愿？", "gz-rules", "96"),
    (GZ+"普通高职专科控制分数线是多少？", "gz-score", "180"),
    ("四川2025年每个本科院校专业组可填几个专业志愿？", "sc-", "6"),
    ("四川2025年普通本科B段最多报多少个院校专业组？", "sc-", "45"),
    ("重庆2025年普通类专业平行志愿的填报单位是什么？", "cq-", "专业"),
    ("贵州2025普通类本科提前批C段要填多少个专业类平行志愿？", "gz-rules", "60"),
    ("根据教育部2025年官方问答，如何避免专项计划志愿无效？", "moe-invalid", "资格"),
    ("贵州2025年专业类平行志愿的单位是一所学校还是一个专业加一所学校？", "gz-", "专业"),
    ("四川2025年普通高考改革后采用院校专业组填报吗？", "sc-", "专业组"),
]
CHARTERS = [
    ("贵州大学", "中外合作项目报考的外语成绩要求？", "guizhou-university", "50%"),
    ("贵州医科大学", "报考前怎么核对体检和色觉限制？", "gmc", "色"),
    ("电子科技大学", "本科招生时专业志愿有没有级差？", "uestc", "级差"),
    ("重庆大学", "同时符合多项加分条件时，章程上限是多少？", "cqu", "20"),
    ("北京邮电大学", "章程对专业调剂怎么说？", "bupt", "调剂"),
    ("西南财经大学", "非英语考生报考金融学经管国际化创新实验班需要注意什么？", "swufe", "英语"),
    ("海南大学", "报考中外合作办学酒店管理的外语单科条件是什么？", "hainanu", "105"),
    ("湖南大学", "本科招生体检按照什么规范？", "hnu", "体检"),
]
ADMISSIONS = [
    ("贵州大学", "计算机", "PHYSICS", "demo_med"),
    ("贵州医科大学", "临床医学", "PHYSICS", "demo_med"),
    ("重庆医科大学", "临床医学", "PHYSICS", "demo_med"),
    ("重庆邮电大学", "计算机", "PHYSICS", "demo_med"),
    ("贵州大学", "法学", "HISTORY", "demo_law"),
    ("贵州财经大学", "金融", "HISTORY", "demo_law"),
    ("四川大学", "历史", "HISTORY", "demo_law"),
    ("贵州大学", "经济", "HISTORY", "demo_law"),
]
PERSONAS = [
    ("demo_med", "请根据我的档案，生成8条以临床医学为软偏好的冲稳保建议。", 8),
    ("demo_law", "根据我的历史类档案推荐7条志愿，法律相关专业优先。", 7),
    ("demo_biz", "根据本人档案，财经类优先，推荐8项。", 8),
    ("demo_skill", "按照我的成绩，帮我做一份7项偏实践的高职志愿建议。", 7),
    ("cc", "结合档案推荐10项，计算机类优先，成都或重庆优先。", 10),
    ("demo_med", "使用我的考生档案生成6条，公办院校优先。", 6),
    ("demo_law", "我想按地区优先选5个匹配志愿，贵州优先。", 5),
    ("demo_skill", "我的成绩适合哪些专科？结合已有档案给我6条。", 6),
]

class Client:
    def __init__(self, base, owner, password):
        self.base = base
        self.s = requests.Session()
        auth = self.obj("POST", "/identify", json={"username":owner,"password":password})
        self.s.headers["Authorization"] = "Bearer " + auth["token"]

    def request(self, method, path, **kw):
        return self.s.request(method, self.base+path, timeout=(6,65), **kw)

    def obj(self, method, path, **kw):
        r = self.request(method,path,**kw)
        r.raise_for_status()
        box = r.json()
        if box.get("code") != 1:
            raise ValueError("project returned an error")
        return box["data"]

    def session(self):
        return "/api/agent/sessions/"+self.obj("POST","/api/agent/sessions")["id"]

    def ask(self, path, question, **kw):
        started=time.monotonic()
        trace=[]
        ev=""
        with self.request("POST",path+"/ask",json={"content":question,"requestId":str(uuid4()),**kw},stream=True) as reply:
            if reply.status_code != 200:
                return {},trace,"HTTP "+str(reply.status_code),time.monotonic()-started
            reply.encoding="utf8"
            for line in reply.iter_lines(decode_unicode=True):
                if line.startswith("event:"):
                    ev=line[6:].strip()
                if not line.startswith("data:"):
                    continue
                entry=json.loads(line[5:])
                if ev=="tool" and entry["status"]!="running":
                    trace.append(entry)
                if ev=="error":
                    return {},trace,entry["code"],time.monotonic()-started
                if ev=="done":
                    return entry["messages"][-1],trace,"",time.monotonic()-started
        return {},trace,"interrupted",time.monotonic()-started

def records_match(db, rows):
    if not rows:
        return False
    with db.cursor() as c:
        for row in rows:
            id=row.get("id")
            c.execute("""SELECT a.data_year,a.min_score,a.min_rank,a.admission_track,p.province_name,s.school_name,m.admission_name
                         FROM gaokao_admission a JOIN province p ON p.id=a.province_id JOIN school s ON s.id=a.school_id
                         JOIN school_major m ON m.id=a.school_major_id WHERE a.id=%s""",(id,))
            actual=c.fetchone()
            if not actual or actual["data_year"]!=2025:
                return False
            for output, field in (("minScore","min_score"),("minRank","min_rank"),("min_score","min_score"),
                                  ("min_rank","min_rank"),("admission_track","admission_track"),("candidate_province","province_name"),
                                  ("school","school_name"),("school_name","school_name"),("major","admission_name"),("admission_name","admission_name")):
                if output in row and row[output]!=actual[field]:
                    return False
    return True

def main():
    parser=argparse.ArgumentParser()
    parser.add_argument("--base",default="http://127.0.0.1:18095")
    parser.add_argument("--database",default="college_navigation_stage_20261208_224634_verified")
    parser.add_argument("--report",default="runtime/output/agent-evaluation.json")
    parser.add_argument("--smoke",action="store_true")
    args=parser.parse_args()
    if not re.fullmatch(r"http://127\.0\.0\.1:[0-9]+",args.base) or not args.database.startswith("college_navigation_stage_"):
        parser.error("use only a local staging instance and database")
    password=os.environ.get("COLLEGE_DEMO_PASSWORD") or getpass("Demo user password: ")
    admin=os.environ.get("COLLEGE_CC_PASSWORD") or getpass("cc password: ")
    names=["cc","demo_med","demo_law","demo_biz","demo_skill"]
    clients={name:Client(args.base,name,admin if name=="cc" else password) for name in names}
    db=connect(database=args.database,autocommit=True)
    status=clients["cc"].obj("GET","/api/agent/status")
    report=ROOT/args.report
    report.parent.mkdir(parents=True,exist_ok=True)
    results=[]
    temporary=[]

    def create(owner):
        cli=clients[owner]
        path=cli.session()
        temporary.append((cli,path))
        return path

    def persist():
        groups=Counter((x["category"],x["passed"]) for x in results)
        times=sorted(x["seconds"] for x in results if "seconds" in x)
        payload={"environment":args.base,"model":status["model"],"index":status["knowledge"],"total":len(results),
                 "passed":sum(x["passed"] for x in results),"byCategory":{k:{"passed":groups[k,True],"total":groups[k,True]+groups[k,False]} for k,_ in sorted(set(groups))},
                 "toolSelection":{"passed":sum(x.get("selected") is True for x in results),"total":sum("selected" in x for x in results)},
                 "checks":{field:{"passed":sum(x.get(field) is True for x in results),"total":sum(field in x for x in results)}
                           for field in ("recallAt5","parameters","databaseMatch","noImplicitSave")},
                 "p95Seconds":times[(len(times)*95+99)//100-1] if times else None,"cases":results}
        report.write_text(json.dumps(payload,ensure_ascii=False,indent=2),"utf8")

    def case(category, owner, question, tool, check, path=None, **kw):
        cli=clients[owner]
        path=path or create(owner)
        before=cli.obj("GET","/api/smart/plans")
        msg,trace,error,elapsed=cli.ask(path,question,**kw)
        arts=msg.get("artifacts",{})
        selected=any(x["tool"] in tool.split("|") and x["status"]=="done" for x in trace)
        no_save=before==cli.obj("GET","/api/smart/plans")
        result={"category":category,"account":owner,"question":question,"seconds":round(elapsed,3),"selected":selected,
                "noImplicitSave":no_save,"tools":[x["tool"]+":"+x["status"] for x in trace],"error":error,
                "answer":msg.get("content",""),"citations":[x["id"] for x in arts.get("sources",[])]}
        ok=False
        if selected and not error:
            ok=check(msg,arts,result)
        result["passed"]=bool(ok and len(trace)<=6 and no_save)
        results.append(result)
        persist()
        print(len(results),category,result["passed"],result["seconds"],result["tools"],error,flush=True)
        return msg,arts

    def citation(doc, word):
        def check(msg,art,result):
            sources=art.get("sources",[])
            result["recallAt5"]=any(s["id"].startswith(doc) and s["sourceUrl"].startswith("https://") for s in sources[:5])
            result["parameters"]=any(s["id"].startswith(doc) for s in sources)
            return result["recallAt5"] and word in msg["content"] and any(s["id"].startswith(doc) and word in s["content"].replace(" ","") for s in sources)
        return check

    def preview(k):
        def check(msg,art,result):
            rows=art.get("preview",{}).get("items",[])
            result["databaseMatch"]=records_match(db,rows)
            result["parameters"]=0<len(rows)<=k
            return result["databaseMatch"] and result["parameters"]
        return check

    def test_status(name, call, accepted):
        status=call().status_code
        results.append({"category":"异常及权限","question":name,"status":status,"passed":status in accepted})
        persist()
        print(len(results),name,status,flush=True)

    try:
        for question,doc,word in POLICY[:1] if args.smoke else POLICY:
            case("政策", "demo_med", question+" 请引用官方原文。","searchKnowledge",citation(doc,word))
        if not args.smoke:
            for school,question,doc,word in CHARTERS:
                case("章程","demo_med","请查"+school+"2025年官方本科招生章程："+question,"searchKnowledge",citation(doc,word))
            for school,major,track,owner in ADMISSIONS:
                def check(msg,art,result):
                    rows=art.get("admissions",[])
                    result["databaseMatch"]=records_match(db,rows)
                    result["parameters"]=bool(rows) and all(school in x["school_name"] and major in x["admission_name"]
                        and x["candidate_province"]=="贵州" and x["admission_track"]==track for x in rows)
                    return result["databaseMatch"] and result["parameters"]
                case("录取",owner,"查询贵州2025年"+("物理类" if track=="PHYSICS" else "历史类")+school+major+"的真实最低分和位次。",
                     "searchAdmissions",check)
        latest=None
        for owner,question,k in PERSONAS[4:5] if args.smoke else PERSONAS:
            path=create(owner)
            msg,art=case("推荐",owner,question,"recommendVolunteers",preview(k),path)
            if msg.get("preview_id") and (latest is None or owner=="cc"):
                latest=(owner,path,msg,art)
        if not args.smoke:
            for name,first,follow in [
                ("cc","按我的志愿档案生成8项，尽量计算机类。","沿用刚才的专业偏好，这次只保留公办学校。"),
                ("demo_med","生成8项，临床医学优先。","继续用上轮偏好，这次只考虑贵州省的学校。"),
                ("demo_law","生成8项，法学类优先。","保留刚才的方案方向，本次只考虑公办。")]:
                path=create(name)
                case("多轮",name,first,"recommendVolunteers",preview(8),path)
                def condition(msg,art,result):
                    rows=art.get("preview",{}).get("items",[])
                    if not preview(8)(msg,art,result):
                        return False
                    with db.cursor() as cursor:
                        for row in rows:
                            cursor.execute("""SELECT p.ownership,s.school_province FROM gaokao_admission a
                                JOIN school s ON s.id=a.school_id JOIN gaokao_school_profile p ON p.school_id=s.id WHERE a.id=%s""",(row["id"],))
                            info=cursor.fetchone()
                            if not info or (name=="demo_med" and info["school_province"]!="贵州") or (name!="demo_med" and info["ownership"]!="公办"):
                                return False
                    return True
                case("多轮",name,follow,"recommendVolunteers|editCurrentPreview|previewPlan",condition,path)
        plan_owner,plan_path,plan_message,plan_artifacts=latest or ("cc",create("cc"),{}, {})
        if not args.smoke:
            def inspected(msg,art,result):
                return bool(art.get("diagnosis"))
            case("方案",plan_owner,"诊断刚才的志愿表，并检查冲稳保缺额和选科。","analyzePlan",inspected,plan_path)
            case("方案",plan_owner,"把志愿表前两项锁定，位置保持不变，不重排其他项。","lockCurrentPreview",
                 lambda m,a,r: len(a.get("preview",{}).get("items",[]))>=2 and all(x.get("locked") for x in a["preview"]["items"][:2]),plan_path)
            case("方案",plan_owner,"把方案中第3项移到第4项，其他条件不变。","editCurrentPreview|previewPlan",preview(10),plan_path)
            case("方案",plan_owner,"删掉第4项，保留其他选项，不要自动补齐。","editCurrentPreview|previewPlan",preview(10),plan_path)
            case("方案","demo_med","对比贵州大学和贵州医科大学在贵州的2025年临床医学录取记录。","compareSchools",
                 lambda m,a,r: len(a.get("comparison",[]))>=2)
        cli=clients[plan_owner]
        plans_url="/api/smart/plans"
        saved=None
        if plan_message.get("preview_id"):
            confirm=plan_path+"/preview/"+plan_message["preview_id"]+"/confirm"
            before=cli.obj("GET",plans_url)
            try:
                blocked=cli.request("POST",confirm,json={"confirmed":False}).status_code
                saved=cli.obj("POST",confirm,json={"confirmed":True,"name":"Agent QA "+uuid4().hex[:12]})
                replay=cli.obj("POST",confirm,json={"confirmed":True,"name":"Agent QA duplicate"})
                detail=cli.obj("GET",plans_url+"/"+str(saved["id"]))
                ok=(blocked==400 and len(cli.obj("GET",plans_url))==len(before)+1 and saved["id"]==replay["id"] and replay["alreadySaved"]
                    and len(detail["snapshot"]["items"])==len(plan_artifacts["preview"]["items"]))
                results.append({"category":"方案","question":"显式确认后保存，重试仅保留一个版本","passed":ok})
            finally:
                if saved:
                    detail=cli.obj("GET",plans_url+"/"+str(saved["id"]))
                    cli.obj("DELETE",plans_url+"/"+str(saved["id"]),params={"version":detail["version"]})
        else:
            results.append({"category":"方案","question":"显式确认后保存","passed":False,"error":"没有可确认的预览"})
        foreign=clients["demo_law" if plan_owner!="demo_law" else "cc"]
        test_status("其他账号读取该会话",lambda:foreign.request("GET",plan_path+"/messages"),{404})
        test_status("其他账号删除该会话",lambda:foreign.request("DELETE",plan_path),{404})
        test_status("确认伪造的预览 ID",lambda:cli.request("POST",plan_path+"/preview/"+str(uuid4())+"/confirm",json={"confirmed":True,"name":"invalid"}),{404})
        test_status("空白问题",lambda:cli.request("POST",plan_path+"/ask",json={"content":"  "}),{400})
    finally:
        for cli,path in reversed(temporary):
            try:
                cli.obj("DELETE",path)
            except (requests.RequestException,ValueError):
                print("Cleanup failed for",path,flush=True)
        db.close()
        persist()

if __name__=="__main__":
    main()
