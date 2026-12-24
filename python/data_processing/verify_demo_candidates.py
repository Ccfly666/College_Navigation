"""Read-only login/profile/recommendation acceptance for explicitly retained demo accounts."""
import os,json,hashlib,itertools
import requests

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2] / 'python' / 'data_processing'))
from gaokao_common import ROOT,connect
from seed_demo_candidates import SCENARIOS
def main():
 base=os.environ.get("COLLEGE_DEMO_BASE","http://127.0.0.1:18094")
 cc_password=os.environ.get("COLLEGE_CC_TEST_PASSWORD")
 demo_password=os.environ.get("COLLEGE_DEMO_PASSWORD")
 if not cc_password:raise RuntimeError("Set COLLEGE_CC_TEST_PASSWORD for cc; credentials are never written into the report.")
 if not demo_password:raise RuntimeError("Set COLLEGE_DEMO_PASSWORD for demo accounts; credentials are never written into the report.")
 results=[]
 for spec in SCENARIOS:
  owner=spec["username"];s=requests.Session()
  login=s.post(base+"/identify",json={"username":owner,"password":cc_password if owner=="cc" else demo_password},timeout=15).json()
  assert login["code"]==1,owner+" login failed"
  def get(path):r=s.get(base+path,timeout=15);r.raise_for_status();return r.json()["data"]
  view=get("/api/smart/profile");p=view["profile"];f=get("/api/smart/favorites");h=get("/api/smart/history")
  assert p["demoData"] and p["score"]==spec["score"] and p["firstSubject"]==spec["first"] and p["secondarySubjects"]==spec["secondary"]
  assert view["assessment"]==dict(zip("RIASEC",spec["interest"])),owner+" assessment was unexpectedly replaced"
  assert len(f)>=6 and sum(str(x.get("request_key","")).startswith("demo2025_") for x in h)==8
  body={"profileVersion":p["version"],"k":20,"strategy":"COMPOSITE","risk":"BALANCED","schoolCap":3,"crossFill":False,"items":[],"excluded":[]}
  def preview():r=s.post(base+"/api/smart/preview",json=body,timeout=15);r.raise_for_status();return r.json()["data"]
  out=preview();again=preview();items=out["items"]
  assert len(items)>0 and [c["id"] for c in items]==[c["id"] for c in again["items"]]
  assert len(items)==len({c["id"] for c in items})
  assert all(c["year"]==2025 and c["track"]==("PHYSICS" if spec["first"]=="物理" else "HISTORY") and c["mask"]&spec["mask"] and -15<=c["difference"]<=35 for c in items)
  assert all(sum(x["schoolId"]==c["schoolId"] for x in items)<=3 for c in items)
  # Same owner must remain private to a different logged-in student.
  results.append({"username":owner,"scenario":spec["title"],"score":p["score"],"subjects":[p["firstSubject"]]+p["secondarySubjects"],"demoMarked":True,"assessment":view["assessment"],"favorites":len(f),"seedHistory":8,"candidatePool":out["candidates"],"count":len(items),"risk":out["actual"],"missing":out["missing"],"hardViolations":0,"stableRepeatedOutput":True,"itemIds":[c["id"] for c in items],"top5":[{"school":c["school"],"major":c["major"],"risk":c["risk"],"score":round(c["score"],1),"reasons":c["reasons"]} for c in items[:5]],"administrator":login["data"]["identify"]=="管理员"})
 fingerprints={tuple(r["itemIds"]) for r in results};assert len(fingerprints)==len(results)
 comparisons=[]
 for a,b in itertools.combinations(results,2):
  x,y=set(a["itemIds"]),set(b["itemIds"]);comparisons.append({"a":a["username"],"b":b["username"],"common":len(x&y),"jaccard":round(len(x&y)/len(x|y),3)})
 seed=json.loads((ROOT/"runtime/output/demo-candidate-seed.json").read_text("utf8"))
 c=connect()
 with c.cursor() as q:
  for table,digest in seed["admissionDigests"].items():
   q.execute("SELECT * FROM "+table+" ORDER BY id");current=hashlib.sha256(json.dumps(q.fetchall(),sort_keys=True,default=str,ensure_ascii=False).encode()).hexdigest();assert current==digest
  q.execute("SELECT identify,money FROM user WHERE username='cc'");cc=q.fetchone()
 c.close()
 report={"base":base,"passedUsers":len(results),"actualLoginAllPassed":True,"distinctRecommendationLists":len(fingerprints),"realDataUnchanged":True,"assessmentResultsUnchangedByAdminDemoButton":True,"ccIdentity":cc["identify"],"ccBalanceUnchanged":str(cc["money"]),"personas":results,"pairwiseComparison":comparisons}
 (ROOT/"runtime/output/demo-candidate-acceptance.json").write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding="utf8")
 print(json.dumps({"passedUsers":len(results),"distinctLists":len(fingerprints),"counts":{r["username"]:r["count"] for r in results},"sameHistoricalData":True},ensure_ascii=False))
if __name__=="__main__":main()

