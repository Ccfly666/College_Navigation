"""Explicit, repeatable demo personas. Never modifies admission rows or existing passwords/balances."""
import argparse,hashlib,json,os,sys
from datetime import datetime,timedelta
from zoneinfo import ZoneInfo
import requests

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import ROOT,connect
SCENARIOS=[
 {"username":"cc","title":"计算机与研究探索","score":600,"first":"物理","secondary":["化学","生物"],"mask":1,"majors":["软件工程","计算机科学与技术"],"categories":["计算机类"],"regions":["四川","湖北","北京"],"cities":["成都市","北京市"],"tags":["985","211"],"interest":[75,90,20,35,45,65]},
 {"username":"demo_med","title":"医学与健康服务","score":570,"first":"物理","secondary":["化学","生物"],"mask":1,"majors":["临床医学","护理学"],"categories":["临床医学类","护理学类"],"regions":["福建","广东","浙江"],"cities":[],"tags":["本科","双一流"],"interest":[55,85,20,90,25,70]},
 {"username":"demo_law","title":"人文、法律与公共服务","score":540,"first":"历史","secondary":["政治","地理"],"mask":2048,"majors":["法学","汉语言文学"],"categories":["法学类","中国语言文学类"],"regions":["湖南","四川","重庆"],"cities":["长沙市","重庆市"],"tags":["本科"],"interest":[15,50,60,85,75,45]},
 {"username":"demo_biz","title":"财经与经营管理","score":470,"first":"历史","secondary":["生物","地理"],"mask":1024,"majors":["会计学","金融学"],"categories":["工商管理类","金融学类"],"regions":["福建","广东"],"cities":["福州市","广州市"],"tags":["本科"],"interest":[15,45,30,55,90,85]},
 {"username":"demo_skill","title":"技能应用与动手实践","score":350,"first":"物理","secondary":["生物","地理"],"mask":16,"majors":["软件技术","计算机应用技术"],"categories":["计算机类"],"regions":["贵州","广西","云南"],"cities":[],"tags":["专科"],"interest":[90,65,20,25,40,60]}
]
PREFIX="demo2025_"
def digest(q,table):
 q.execute("SELECT * FROM "+table+" ORDER BY id")
 return hashlib.sha256(json.dumps(q.fetchall(),sort_keys=True,default=str,ensure_ascii=False).encode()).hexdigest()
def main():
 parser=argparse.ArgumentParser();parser.add_argument("--database",default="college_navigation");parser.add_argument("--base",default="http://127.0.0.1:18094");parser.add_argument("--apply",action="store_true");a=parser.parse_args()
 if not a.apply:print("Use --apply to initialize the explicitly named demo personas.");return
 demo_password=os.environ.get("DEMO_PASSWORD","")
 if not demo_password: raise RuntimeError("Set DEMO_PASSWORD before initializing demo personas; passwords are not stored in source.")
 c=connect(database=a.database);reports=[]
 try:
  with c.cursor() as q:
   q.execute("SET time_zone='+08:00'")
   q.execute("SELECT username,password,money,identify FROM user WHERE username='cc'");cc_before=q.fetchone()
   if not cc_before:raise RuntimeError("cc does not exist; do not create or replace this account")
   admission_before={t:digest(q,t) for t in ["gaokao_admission","school_major","major"]}
  # Account creation uses the existing BCrypt registration flow; never resets an existing password.
  for spec in SCENARIOS[1:]:
   s=requests.Session();r=s.post(a.base+"/identify",json={"username":spec["username"],"password":demo_password},timeout=15).json()
   if r.get("code")!=1:
    r=s.post(a.base+"/signin",json={"username":spec["username"],"password":demo_password,"identify":"学生","sex":"未知","phone":"","email":""},timeout=15).json()
    if r.get("code")!=1:raise RuntimeError("Refuse to overwrite an existing account: "+spec["username"])
  now=datetime.now(ZoneInfo("Asia/Shanghai")).replace(tzinfo=None)
  with c.cursor() as q:
   for spec in SCENARIOS:
    owner=spec["username"]
    q.execute("SELECT id,major_name FROM major WHERE major_name IN (%s,%s)",spec["majors"]);majors={r["major_name"]:r["id"] for r in q.fetchall()}
    if len(majors)!=len(spec["majors"]):raise RuntimeError("Major mapping incomplete")
    q.execute("SELECT DISTINCT city FROM gaokao_school_profile WHERE city IS NOT NULL");cities={r["city"] for r in q.fetchall()}
    wanted_cities=[city for city in spec["cities"] if city in cities]
    profile={"province":"贵州","score":spec["score"],"rank":None,"firstSubject":spec["first"],"secondarySubjects":spec["secondary"],"must":{},"exclude":{},"prefer":{"major":[str(majors[n]) for n in spec["majors"]],"category":spec["categories"],"province":spec["regions"],"city":wanted_cities,"tags":spec["tags"],"ownership":["公办"]},"useFavorites":True,"useHistory":True,"useAssessment":True,"demoData":True,"demoScenario":f"演示测试 · {spec['title']} · {spec['score']}分"}
    # Candidate rows come from the same actual province/year/track/mask/score domain.
    q.execute("""SELECT a.id,a.school_id,a.major_id,a.school_major_id,s.school_name,sm.admission_name,mi.category,p.province_name region,sp.city
    FROM gaokao_admission a JOIN province pv ON pv.id=a.province_id JOIN school s ON s.id=a.school_id
    JOIN province p ON p.id=s.school_province JOIN school_major sm ON sm.id=a.school_major_id
    LEFT JOIN major_interest_mapping mi ON mi.major_id=a.major_id LEFT JOIN gaokao_school_profile sp ON sp.school_id=s.id
    WHERE a.data_year=2025 AND pv.province_name='贵州' AND a.admission_track=%s AND a.min_score BETWEEN %s AND %s
      AND a.subject_mask BETWEEN 1 AND 4095 AND (a.subject_mask & %s)>0
      AND a.batch NOT REGEXP '提前|艺术|体育'
      AND CONCAT(COALESCE(sm.admission_name,''),' ',COALESCE(a.batch,''),' ',COALESCE(a.major_group,'')) NOT REGEXP '专项|定向|预科|军队|公安|公费|优师|免费师范|地方免费|特殊类型'
    ORDER BY a.id""",("PHYSICS" if spec["first"]=="物理" else "HISTORY",spec["score"]-35,spec["score"]+15,spec["mask"]))
    pool=q.fetchall()
    if len(pool)<10:raise RuntimeError("Insufficient actual qualified records for "+owner)
    ranked=sorted(pool,key=lambda r:(r["major_id"] not in majors.values(),r["category"] not in spec["categories"],r["region"] not in spec["regions"],r["id"]))
    relations=[];schools=[]
    for row in ranked:
     if row["school_major_id"] not in {r["school_major_id"] for r in relations}:relations.append(row)
     if row["school_id"] not in {r["school_id"] for r in schools}:schools.append(row)
     if len(relations)>=2 and len(schools)>=2:break
    assessment=dict(zip("RIASEC",spec["interest"]))
    assert all(0<=v<=100 and v%5==0 for v in assessment.values())
    q.execute("""INSERT INTO candidate_profile(owner,profile_json,assessment_json,assessment_at) VALUES(%s,%s,%s,%s)
     ON DUPLICATE KEY UPDATE profile_json=VALUES(profile_json),assessment_json=VALUES(assessment_json),assessment_at=VALUES(assessment_at),version=version+1,updated_at=CURRENT_TIMESTAMP""",(owner,json.dumps(profile,ensure_ascii=False),json.dumps(assessment),now))
    faves=[("major",majors[n]) for n in spec["majors"]]+[("school",r["school_id"]) for r in schools[:2]]+[("relation",r["school_major_id"]) for r in relations[:2]]
    for kind,oid in faves:
     q.execute("INSERT IGNORE INTO user_favorite(owner,object_type,object_id) VALUES(%s,%s,%s)",(owner,kind,oid))
    event_objects=[
     {"major":[str(majors[spec["majors"][0]])]},
     {"major":[str(majors[spec["majors"][0]])],"province":[spec["regions"][0]]},
     {"major":[str(majors[spec["majors"][1]])]},
     {"school":[str(schools[0]["school_id"])]},
     {"relation":[str(relations[0]["school_major_id"])]},
     {"province":[spec["regions"][0]],"tags":[spec["tags"][0]]},
     {"major":[str(majors[spec["majors"][0]])]},
     {"province":[spec["regions"][-1]]}
    ]
    for i,(objects,days) in enumerate(zip(event_objects,[0,1,2,3,6,10,15,29])):
     q.execute("""INSERT INTO user_search_history(owner,request_key,event_json,created_at) VALUES(%s,%s,%s,%s)
      ON DUPLICATE KEY UPDATE event_json=VALUES(event_json),created_at=VALUES(created_at)""",(owner,PREFIX+owner+"_"+str(i+1),json.dumps(objects,ensure_ascii=False),now-timedelta(days=days,hours=i%4)))
    reports.append({"username":owner,"scenario":spec["title"],"profile":profile,"assessment":assessment,"candidatePool":len(pool),"seededFavorites":[{"type":kind,"objectId":oid} for kind,oid in faves],"sampleRelations":[{"school":r["school_name"],"major":r["admission_name"],"relationId":r["school_major_id"]} for r in relations[:2]],"historyEvents":len(event_objects)})
   admission_after={t:digest(q,t) for t in admission_before}
   assert admission_before==admission_after
   q.execute("SELECT username,password,money,identify FROM user WHERE username='cc'");assert q.fetchone()==cc_before
   c.commit()
  result={"database":a.database,"seedVersion":"demo2025-v1","markedDemo":True,"ccCredentialsBalanceIdentityPreserved":True,"admissionTablesUnchanged":admission_before==admission_after,"admissionDigests":admission_after,"personas":reports}
  (ROOT/"runtime/output/demo-candidate-seed.json").write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding="utf8")
  lines=["# 演示测试账号","", "所有画像、兴趣与行为均为演示测试数据；录取记录保持原样，推荐由实际算法实时生成。","", "| 账号 | 登录密码 | 成绩 / 选科 | 兴趣方向 |","|---|---|---|---|"]
  for spec in SCENARIOS:lines.append(f"| {spec['username']} | {'保持原密码' if spec['username']=='cc' else demo_password} | 贵州 {spec['score']}分 / {spec['first']}+{'+'.join(spec['secondary'])} | {spec['title']} |")
  lines+=["","打开首页左侧「智能志愿」后会自动生成本人的推荐。第一步查看完整档案，右上角查看收藏和足迹。","cc 保持管理员身份、原密码、余额、订单不变；志愿测评的管理员测试按钮可直接查看示例报告，不覆盖画像。","","重复运行初始化脚本会更新这5个账号的演示档案和8条种子足迹，不删除其他历史行为；不会重置任何已有账号的密码。","", "管理员与学生测试账号应仅用于受控演示；本说明中的密码只属于本轮新建的演示账号。"]
  (ROOT/"runtime/config/demo-accounts.md").write_text("\n".join(lines)+"\n",encoding="utf8")
  print(json.dumps({"personas":[{"username":r["username"],"candidatePool":r["candidatePool"],"scenario":r["scenario"]} for r in reports],"admissionUnchanged":True,"ccProtected":True},ensure_ascii=False))
 finally:c.close()
if __name__=="__main__":main()

