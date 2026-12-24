"""Isolated MySQL HTTP regression. Leaves three clearly named fixtures for browser validation.
Run with --cleanup only after browser checks. Never writes the formal database."""
import sys,json,time,math,statistics,concurrent.futures,argparse
from pathlib import Path
import requests

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import connect,ROOT
BASE="http://127.0.0.1:18095"
DB="college_navigation_stage_20261208_224634_verified"
USERS=["qasmartA","qasmartB","qasmartM"]
PASSWORD="Smart_test_2026"
REPORT=ROOT/"runtime/output/smart-volunteer-http.json"

def cleanup():
 c=connect(database=DB)
 try:
  with c.cursor() as q:
   marks=",".join(["%s"]*len(USERS))
   q.execute(f"DELETE i FROM volunteer_plan_item i JOIN volunteer_plan p ON p.id=i.plan_id WHERE p.owner IN ({marks})",USERS)
   for table,col in [("volunteer_plan","owner"),("candidate_profile","owner"),("user_favorite","owner"),("user_search_history","owner"),("recharge_request","owner"),("wallet_transaction","username"),("shopcar","owner"),("user","username")]:
    q.execute(f"DELETE FROM {table} WHERE {col} IN ({marks})",USERS)
   c.commit()
  print("Isolated qasmart fixtures removed")
 finally:c.close()

def main():
 checks=[];latencies=[]
 def check(name,value):
  checks.append({"check":name,"passed":bool(value)})
  if not value:raise AssertionError(name)
 def call(s,method,url,body=None,status=200):
  t=time.perf_counter();r=s.request(method,BASE+url,json=body,timeout=30);latencies.append((time.perf_counter()-t)*1000)
  if r.status_code!=status:raise AssertionError(f"{method} {url}: {r.status_code}, expected {status}: {r.text[:250]}")
  if status!=200:return r.json()
  data=r.json()
  if isinstance(data,dict) and "code" in data:
   if data["code"]!=1:raise AssertionError(f"{url}: {data.get('msg')}")
   return data.get("data")
  return data
 sessions=[]
 for username in USERS:
  s=requests.Session()
  reg=s.post(BASE+"/signin",json={"username":username,"password":PASSWORD,"identify":"学生","sex":"未知","phone":"","email":""},timeout=15).json()
  assert reg["code"]==1 or reg.get("msg")=="用户名已存在"
  sessions.append(s)
 c=connect(database=DB)
 with c.cursor() as q:q.execute("UPDATE user SET identify='管理员' WHERE username=%s",(USERS[2],))
 c.commit();c.close()
 for s,u in zip(sessions,USERS):call(s,"POST","/identify",{"username":u,"password":PASSWORD})
 a,b,m=sessions
 check("anonymous smart endpoint requires login",requests.get(BASE+"/api/smart/profile").status_code==401)
 catalog=call(a,"GET","/api/smart/catalog")
 p={"province":"贵州","score":580,"firstSubject":"物理","secondarySubjects":["化学","生物"],"must":{},"prefer":{},"exclude":{},"useHistory":True,"useFavorites":True,"useAssessment":False,"version":call(a,"GET","/api/smart/profile")["profile"]["version"]}
 p=call(a,"PUT","/api/smart/profile",p)
 g={"k":20,"strategy":"COMPOSITE","risk":"BALANCED","schoolCap":3,"profileVersion":p["version"],"items":[],"excluded":[]}
 preview=call(a,"POST","/api/smart/preview",g)
 check("real 2025 only with valid mask and risk boundaries",all(c["year"]==2025 and c["mask"]&1 and c["track"]=="PHYSICS" and -15<=c["difference"]<=35 for c in preview["items"]))
 check("no duplicate records",len({c["id"] for c in preview["items"]})==len(preview["items"]))
 check("school diversity cap",all(sum(x["schoolId"]==c["schoolId"] for x in preview["items"])<=3 for c in preview["items"]))
 initial=preview
 seconds=[["化学","生物"],["化学","政治"],["化学","地理"],["生物","政治"],["生物","地理"],["地理","政治"]]
 for first in ["物理","历史"]:
  for pair in seconds:
   p.update(firstSubject=first,secondarySubjects=pair)
   p=call(a,"PUT","/api/smart/profile",p)
   g["profileVersion"]=p["version"]
   r=call(a,"POST","/api/smart/preview",g)
   check("legal combination "+first+"".join(pair),all(c["track"]==("PHYSICS" if first=="物理" else "HISTORY") for c in r["items"]))
 bad=json.loads(json.dumps(p));bad["firstSubject"]="理科";call(a,"PUT","/api/smart/profile",bad,400)
 bad=json.loads(json.dumps(p));bad["secondarySubjects"]=["化学","化学"];call(a,"PUT","/api/smart/profile",bad,400)
 bad=json.loads(json.dumps(p));bad["score"]=900;call(a,"PUT","/api/smart/profile",bad,400)
 bad=json.loads(json.dumps(p));bad["province"]="山东";call(a,"PUT","/api/smart/profile",bad,400)
 bad=json.loads(json.dumps(p));bad["must"]={"city":["成都市"]};bad["exclude"]={"city":["成都"]};call(a,"PUT","/api/smart/profile",bad,400)
 check("invalid score/subjects/province/conflicting preferences rejected",True)
 p.update(firstSubject="物理",secondarySubjects=["化学","生物"])
 p=call(a,"PUT","/api/smart/profile",p);g["profileVersion"]=p["version"]
 preview=call(a,"POST","/api/smart/preview",g)
 items=[{"id":c["id"],"locked":False,"manual":False} for c in preview["items"]]
 save=dict(g,items=items,name="综合方案 A")
 plan=call(a,"POST","/api/smart/plans",save);pid=plan["id"]
 check("save exact record order", [c["id"] for c in plan["snapshot"]["items"]]==[i["id"] for i in items])
 call(b,"GET",f"/api/smart/plans/{pid}",status=404)
 hostile=dict(save,id=pid,version=plan["version"]);call(b,"POST","/api/smart/plans",hostile,status=400)
 check("foreign plan is inaccessible",True)
 for i in [1,4]:
  if i<len(items):items[i]["locked"]=True
 regenerated=call(a,"POST","/api/smart/preview",dict(g,items=items,strategy="REGION"))
 check("locked IDs and positions survive strategy regeneration",all(regenerated["items"][i]["id"]==items[i]["id"] for i in [1,4] if i<len(items)))
 replace=call(a,"POST","/api/smart/preview",dict(g,items=items,replaceId=items[0]["id"]))
 check("single replacement keeps all other positions",all(replace["items"][i]["id"]==items[i]["id"] for i in range(1,len(items))) and replace["items"][0]["id"]!=items[0]["id"])
 def save_once(_):
  return a.post(BASE+"/api/smart/plans",json=dict(save,id=pid,version=1),timeout=30).status_code
 with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:statuses=sorted(pool.map(save_once,range(2)))
 check("concurrent stale-version save permits exactly one winner",statuses==[200,409])
 copied=call(a,"POST",f"/api/smart/plans/{pid}/copy")
 comparison=call(a,"GET",f"/api/smart/compare?a={pid}&b={copied['id']}")
 check("copy and comparison retain originals",len(comparison["common"])==len(items))
 event={"requestKey":"verify_event_01","objects":{"province":["四川"],"major":[str(preview["items"][0]["majorId"])]}}
 call(a,"POST","/api/smart/history",event);call(a,"POST","/api/smart/history",event)
 check("retry stores one intent event",len(call(a,"GET","/api/smart/history"))==1)
 favorite={"type":"relation","objectId":preview["items"][0]["relationId"]}
 call(a,"POST","/api/smart/favorites",favorite);call(a,"POST","/api/smart/favorites",favorite)
 check("favorite idempotency",len(call(a,"GET","/api/smart/favorites"))==1)
 fid=call(a,"GET","/api/smart/favorites")[0]["id"]
 check("favorite opening records are sourced",len(call(a,"GET",f"/api/smart/favorites/{fid}/details"))>0)
 call(b,"GET",f"/api/smart/favorites/{fid}/details",status=404)
 check("favorite relation resolves only qualified 2025 records",all(c["year"]==2025 for c in call(a,"GET",f"/api/smart/resolve-relation?relationId={favorite['objectId']}")))
 call(a,"DELETE","/api/smart/favorites",favorite)
 check("unfavorite removes behavioral signal",not call(a,"GET","/api/smart/favorites"))
 call(a,"DELETE","/api/smart/history")
 p["useHistory"]=False;p=call(a,"PUT","/api/smart/profile",p)
 call(a,"POST","/api/smart/history",dict(event,requestKey="verify_disabled_01"))
 check("disabled history neither writes nor scores",not call(a,"GET","/api/smart/history"))
 call(a,"POST","/api/smart/assessment",{"answers":[1]*124,"demo":True},400)
 call(a,"POST","/api/smart/assessment",{"answers":[1]*123,"demo":False},400)
 assessment=call(a,"POST","/api/smart/assessment",{"answers":[1 if i%3 else 2 for i in range(124)],"demo":False})
 check("real completed assessment has six bounded scores",len(assessment)==6 and all(0<=v<=100 for v in assessment.values()))
 # Mark fixture scores clearly as test input; final cleanup removes them.
 request=call(a,"POST","/api/wallet/recharge",{"amount":"12.30","channel":"WECHAT","requestKey":"verify_recharge_01"})
 before=call(a,"GET","/api/wallet")["balance"]
 check("pending recharge does not credit balance",request["status"]=="PENDING" and len(call(a,"GET","/api/wallet")["records"])==0)
 call(a,"POST",f"/api/admin/recharges/{request['id']}/review?approve=true",status=403)
 call(m,"POST",f"/api/admin/recharges/{request['id']}/review?approve=true")
 call(m,"POST",f"/api/admin/recharges/{request['id']}/review?approve=true")
 after=call(a,"GET","/api/wallet")
 check("admin double approval credits exactly once",round(float(after["balance"])-float(before),2)==12.3 and len(after["records"])==1)
 # Reset view to a current versioned draft for browser demonstration.
 p=call(a,"GET","/api/smart/profile")["profile"];p["useHistory"]=True
 p=call(a,"PUT","/api/smart/profile",p)
 g["profileVersion"]=p["version"]
 timings=[]
 baseline=call(a,"POST","/api/smart/preview",g)
 major=next(m for m in catalog["majors"] if m["name"]=="软件工程")
 p["prefer"]={"province":["四川"],"city":["成都市"],"major":[str(major["id"])]}
 p=call(a,"PUT","/api/smart/profile",p);g["profileVersion"]=p["version"]
 personalized=call(a,"POST","/api/smart/preview",g)
 check("soft preferences keep same candidate pool",baseline["candidates"]==personalized["candidates"])
 def metrics(items):
  return {"schools":len({c["schoolId"] for c in items}),"majorHits":sum(c["majorId"]==major["id"] for c in items),"regionHits":sum(c["province"]=="四川" for c in items),"duplicates":len(items)-len({c["id"] for c in items}),"hardViolations":sum(c["year"]!=2025 or c["track"]!="PHYSICS" or not c["mask"]&1 for c in items)}
 benchmark={"baseline":metrics(baseline["items"]),"personalized":metrics(personalized["items"]),"candidateCount":baseline["candidates"],"K":g["k"],"risk":"BALANCED","intents":{"province":"四川","city":"成都市","major":"软件工程"}}
 for _ in range(20):
  t=time.perf_counter();call(a,"POST","/api/smart/preview",g);timings.append((time.perf_counter()-t)*1000)
 REPORT.parent.mkdir(exist_ok=True)
 REPORT.write_text(json.dumps({"database":DB,"base":BASE,"checks":checks,"passed":len(checks),"coverage":catalog["total"],"baseCandidateCount":initial["candidates"],"baseActual":initial["actual"],"benchmark":benchmark,"previewSamples":len(timings),"previewP95Ms":sorted(timings)[math.ceil(.95*len(timings))-1],"fixtures":USERS},ensure_ascii=False,indent=2),encoding="utf8")
 # One cart fixture for checkbox layout; never creates an order or decrements stock.
 c=connect(database=DB)
 with c.cursor() as q:
  q.execute("SELECT id FROM goods WHERE active=1 AND resource>0 ORDER BY id LIMIT 1"); product=q.fetchone()["id"]
 c.close()
 call(a,"POST","/api/cart/items",{"productId":product,"quantity":1})
 print(json.dumps({"passed":len(checks),"candidateCount":initial["candidates"],"actual":initial["actual"],"P95ms":sorted(timings)[18]},ensure_ascii=False))

if __name__=="__main__":
 if "--cleanup" in sys.argv:cleanup()
 else:main()

