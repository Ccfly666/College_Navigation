package com.lyh.collegenavigation.recommendation;
import com.lyh.collegenavigation.service.VolunteerService;
import static com.lyh.collegenavigation.recommendation.SmartTypes.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.lyh.collegenavigation.service.NewGaokaoPolicy;
import java.util.*;
import java.time.*;
import java.sql.Timestamp;
import java.util.stream.*;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SmartService {
 private final org.springframework.jdbc.core.JdbcTemplate db;private final SmartRepository repo;private final SmartEngine engine;private final ObjectMapper json;private final NewGaokaoPolicy policy;private final TransactionTemplate tx;
 private static final ZoneId ZONE=ZoneId.of("Asia/Shanghai");
 public SmartService(SmartRepository repo,SmartEngine engine,ObjectMapper json,NewGaokaoPolicy policy,PlatformTransactionManager manager){
  this.db=repo.jdbc();this.repo=repo;this.engine=engine;this.json=json;this.policy=policy;tx=new TransactionTemplate(manager);
 }
 private String encode(Object value){try{return json.writeValueAsString(value);}catch(Exception e){throw new IllegalStateException(e);}}
 private <T>T decode(String value,Class<T> type){try{return json.readerFor(type).without(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).readValue(value);}catch(Exception e){throw new IllegalStateException("存储数据格式异常",e);}}
 private Map<String,List<String>> objects(String text){try{return json.readValue(text,new TypeReference<Map<String,List<String>>>(){});}catch(Exception e){throw new IllegalStateException(e);}}
 private Map<String,Double> assessment(String owner){
  List<String> rows=db.queryForList("SELECT assessment_json FROM candidate_profile WHERE owner=?",String.class,owner);
  if(rows.isEmpty()||rows.get(0)==null)return Collections.emptyMap();
  try{return json.readValue(rows.get(0),new TypeReference<Map<String,Double>>(){});}catch(Exception e){throw new IllegalStateException(e);}
 }
 public Profile profile(String owner){
  List<Map<String,Object>> rows=db.queryForList("SELECT profile_json,version FROM candidate_profile WHERE owner=?",owner);
  if(rows.isEmpty())return new Profile();
  Profile p=decode((String)rows.get(0).get("profile_json"),Profile.class);p.version=((Number)rows.get(0).get("version")).longValue();return p;
 }
 public Map<String,Object> profileView(String owner){Map<String,Object> out=new LinkedHashMap<>();out.put("profile",profile(owner));out.put("assessment",assessment(owner));return out;}
 public void validateProfile(Profile p,boolean complete){
  if(p==null||p.must==null||p.prefer==null||p.exclude==null||p.secondarySubjects==null)throw bad("档案格式无效");
  if(p.score!=null&&(p.score<0||p.score>750))throw bad("分数须在0至750分");
  if(p.rank!=null&&p.rank<1)throw bad("位次须为正数");
  if(p.firstSubject!=null&&!p.firstSubject.isEmpty()&&!Arrays.asList("物理","历史").contains(p.firstSubject))throw bad("首选只支持物理或历史");
  if(p.secondarySubjects.size()>2||new HashSet<>(p.secondarySubjects).size()!=p.secondarySubjects.size()||!Arrays.asList("化学","生物","政治","地理").containsAll(p.secondarySubjects))throw bad("再选必须从化学、生物、政治、地理中不重复选两科");
  if(p.province!=null&&!p.province.isEmpty()&&policy.firstExamYear(p.province)>2025)throw bad("该省2025年尚未适用3+1+2");
  if(complete){
   if(p.province==null||p.province.isEmpty()||p.score==null||p.firstSubject==null||p.firstSubject.isEmpty()||p.secondarySubjects.size()!=2)throw bad("请补全考生省份、分数、首选1科及再选2科");
   if(!Arrays.asList("物理","历史").contains(p.firstSubject)||!new HashSet<>(Arrays.asList("化学","生物","政治","地理")).containsAll(p.secondarySubjects)||new HashSet<>(p.secondarySubjects).size()!=2)throw bad("非法选科组合");
   com.lyh.collegenavigation.service.VolunteerService.subjectOption(p.firstSubject+String.join("",p.secondarySubjects));
  }
  for(Map<String,List<String>> m:Arrays.asList(p.must,p.prefer,p.exclude)){
   if(!SmartEngine.DIMS.containsAll(m.keySet()))throw bad("未知偏好维度");
   for(List<String> list:m.values())if(list==null||list.size()>100||list.stream().anyMatch(s->s==null||s.isEmpty()||s.length()>100))throw bad("偏好值无效");
  }
  for(String dim:SmartEngine.DIMS){
   Set<String> denied=p.exclude.getOrDefault(dim,Collections.emptyList()).stream().map(SmartEngine::norm).collect(Collectors.toSet());
   for(String value:p.must.getOrDefault(dim,Collections.emptyList()))if(denied.contains(SmartEngine.norm(value)))throw bad("必须与排除条件冲突："+dim);
   for(String value:p.prefer.getOrDefault(dim,Collections.emptyList()))if(denied.contains(SmartEngine.norm(value)))throw bad("优先与排除条件冲突："+dim);
  }
 }
 public Profile saveProfile(String owner,Profile p){
  validateProfile(p,false);validatePreferences(p);
  tx.execute(status->{
   if(p.version==0){
    int n=db.update("INSERT IGNORE INTO candidate_profile(owner,profile_json) VALUES(?,?)",owner,encode(p));if(n==0)throw conflict("档案已创建，请重新加载");
   }else if(db.update("UPDATE candidate_profile SET profile_json=?,version=version+1,updated_at=CURRENT_TIMESTAMP WHERE owner=? AND version=?",encode(p),owner,p.version)!=1)throw conflict("档案已更新，请重新加载");
   return null;
  });return profile(owner);
 }
 @SuppressWarnings("unchecked") private void validatePreferences(Profile p){
  Map<String,Object> cat=repo.catalog();Map<String,Set<String>> valid=new HashMap<>();
  valid.put("province",new HashSet<>((List<String>)cat.get("provinces")));valid.put("city",new HashSet<>((List<String>)cat.get("cities")));valid.put("category",new HashSet<>((List<String>)cat.get("categories")));
  valid.put("major",((List<Map<String,Object>>)cat.get("majors")).stream().map(r->""+r.get("id")).collect(Collectors.toSet()));
  valid.put("tags",new HashSet<>(Arrays.asList("985","211","双一流","本科","专科")));valid.put("ownership",new HashSet<>(Arrays.asList("公办","民办","中外合作办学","内地与港澳台地区合作办学")));
  for(Map<String,List<String>> m:Arrays.asList(p.must,p.prefer,p.exclude))for(Map.Entry<String,List<String>> e:m.entrySet())for(String value:e.getValue())if(valid.get(e.getKey()).stream().noneMatch(x->SmartEngine.norm(x).equals(SmartEngine.norm(value))))throw bad("未识别的偏好值："+e.getKey()+" / "+value);
 }
 public Map<String,Object> catalog(){return repo.catalog();}
 public Map<String,Double> saveAssessment(String owner,Assessment a){
  if(a.demo)throw bad("快捷演示答案不进入考生画像");
  if(a.answers==null||a.answers.length!=124)throw bad("须完成124题");
  Map<String,Double> result=new LinkedHashMap<>();for(char code:"RIASEC".toCharArray())result.put(""+code,0.);
  for(int i=0;i<124;i++){if(a.answers[i]!=1&&a.answers[i]!=2)throw bad("答案只能为1或2");if(i<120&&a.answers[i]==1){String code=""+ "RIASEC".charAt(i/20);result.put(code,result.get(code)+5);}}
  tx.execute(status->{
   db.update("INSERT IGNORE INTO candidate_profile(owner,profile_json) VALUES(?,?)",owner,encode(new Profile()));
   db.update("UPDATE candidate_profile SET assessment_json=?,assessment_at=CURRENT_TIMESTAMP,version=version+1 WHERE owner=?",encode(result),owner);return null;
  });return result;
 }
 public List<Map<String,Object>> favorites(String owner){
  return db.queryForList("SELECT f.*,CASE f.object_type WHEN 'school' THEN s.school_name WHEN 'major' THEN m.major_name ELSE CONCAT(rs.school_name,' · ',sm.admission_name) END name,mi.category,p.city,sm.notes AS admission_note FROM user_favorite f LEFT JOIN school s ON f.object_type='school' AND s.id=f.object_id LEFT JOIN major m ON f.object_type='major' AND m.id=f.object_id LEFT JOIN school_major sm ON f.object_type='relation' AND sm.id=f.object_id LEFT JOIN school rs ON rs.id=sm.school_id LEFT JOIN major_interest_mapping mi ON mi.major_id=COALESCE(m.id,sm.major_id) LEFT JOIN gaokao_school_profile p ON p.school_id=COALESCE(s.id,rs.id) WHERE f.owner=? ORDER BY f.id DESC",owner);
 }
 public void favorite(String owner,Favorite f,boolean add){
  String table="school".equals(f.type)?"school":"major".equals(f.type)?"major":"relation".equals(f.type)?"school_major":null;
  if(table==null||f.objectId<1)throw bad("无效收藏对象");
  if(add){
   if(db.queryForObject("SELECT COUNT(*) FROM "+table+" WHERE id=?",Integer.class,f.objectId)!=1)throw bad("收藏对象不存在");
   db.update("INSERT IGNORE INTO user_favorite(owner,object_type,object_id) VALUES(?,?,?)",owner,f.type,f.objectId);
  }else db.update("DELETE FROM user_favorite WHERE owner=? AND object_type=? AND object_id=?",owner,f.type,f.objectId);
 }
 public List<Map<String,Object>> history(String owner){return db.queryForList("SELECT id,request_key,event_json,created_at FROM user_search_history WHERE owner=? ORDER BY id DESC LIMIT 500",owner);}
 public void deleteHistory(String owner,Long id){if(id==null)db.update("DELETE FROM user_search_history WHERE owner=?",owner);else db.update("DELETE FROM user_search_history WHERE owner=? AND id=?",owner,id);}
 @SuppressWarnings("unchecked") public void record(String owner,Event event){
  if(!profile(owner).useHistory)return;
  if(event.requestKey==null||!event.requestKey.matches("[A-Za-z0-9_-]{8,80}")||event.objects==null||event.objects.size()>8)throw bad("无效足迹");
  Set<String> allowed=new HashSet<>(Arrays.asList("school","major","relation","category","city","province","tags"));
  if(!allowed.containsAll(event.objects.keySet()))throw bad("不保存原始搜索文字、分数或联系方式");
  Map<String,List<String>> clean=new LinkedHashMap<>();Map<String,Object> cat=catalog();
  for(Map.Entry<String,List<String>> e:event.objects.entrySet()){
   if(e.getValue()==null||e.getValue().size()>30)throw bad("足迹对象过多");
   List<String> ids=new ArrayList<>();
   for(String value:new LinkedHashSet<>(e.getValue())){
    if(value==null||value.length()>100)throw bad("无效足迹对象");
    if(Arrays.asList("school","major","relation").contains(e.getKey())){
     if(!value.matches("[1-9][0-9]{0,9}"))throw bad("对象ID无效");
     String table="relation".equals(e.getKey())?"school_major":e.getKey();
     if(db.queryForObject("SELECT COUNT(*) FROM "+table+" WHERE id=?",Integer.class,Long.valueOf(value))<1)throw bad("对象不存在");
    }else {
     List<String> valid="tags".equals(e.getKey())?Arrays.asList("985","211","双一流","本科","专科"):(List<String>)cat.get("category".equals(e.getKey())?"categories":e.getKey()+"s");
     if(valid==null||valid.stream().noneMatch(s->SmartEngine.norm(s).equals(SmartEngine.norm(value))))throw bad("未知查询标签");
    }ids.add(SmartEngine.norm(value));
   }
   if(!ids.isEmpty())clean.put(e.getKey(),ids);
  }
  if(clean.isEmpty())return;
  String data=encode(clean);
  List<String> old=db.queryForList("SELECT event_json FROM user_search_history WHERE owner=? AND request_key=?",String.class,owner,event.requestKey);
  if(!old.isEmpty()&&!old.get(0).equals(data))throw conflict("同一次查询不能更换内容");
  db.update("INSERT IGNORE INTO user_search_history(owner,request_key,event_json) VALUES(?,?,?)",owner,event.requestKey,data);
  String stored=db.queryForObject("SELECT event_json FROM user_search_history WHERE owner=? AND request_key=?",String.class,owner,event.requestKey);
  if(!data.equals(stored))throw conflict("同一次查询不能更换内容");
 }
 private Map<String,Double> historyScores(String owner,Profile p){
  if(!p.useHistory)return Collections.emptyMap();
  List<Map<String,Object>> rows=db.queryForList("SELECT event_json,created_at FROM user_search_history WHERE owner=? AND created_at>=DATE_SUB(CURRENT_TIMESTAMP,INTERVAL 31 DAY) ORDER BY id",owner);
  for(Map<String,Object> row:rows){row.put("objects",objects((String)row.get("event_json")));row.put("day",((Timestamp)row.get("created_at")).toInstant().atZone(ZONE).toLocalDate());}
  return SmartEngine.history(rows,LocalDate.now(ZONE));
 }
 private List<Candidate> scored(String owner,Profile p,Generate g,boolean window){
  Map<String,Set<String>> f=new HashMap<>();if(p.useFavorites)for(Map<String,Object> row:favorites(owner))f.computeIfAbsent((String)row.get("object_type"),k->new HashSet<>()).add(""+row.get("object_id"));
  Map<String,String> categories=new HashMap<>();for(Map<String,Object> row:db.queryForList("SELECT major_id,category FROM major_interest_mapping"))categories.put(""+row.get("major_id"),(String)row.get("category"));
  Map<String,Double> a=p.useAssessment?assessment(owner):Collections.emptyMap(),h=historyScores(owner,p);
  Set<String> unique=new HashSet<>();List<Candidate> result=new ArrayList<>();
  for(Candidate c:repo.candidates(p,window,g.items.stream().map(i->i.id).collect(Collectors.toList())))if(unique.add(c.identity)){engine.score(c,p,a,f,h,g.strategy,categories);result.add(c);}
  return result;
 }
 private void validateRequest(Generate g){
  engine.quotas(g.k,g.risk);
  if(g.items==null||g.items.size()>100||g.excluded==null||g.excluded.size()>2000)throw bad("方案条目数量无效");
  if(g.excluded.stream().anyMatch(x->x==null||x<1))throw bad("排除记录ID无效");
  Set<Long> ids=new HashSet<>();for(Item i:g.items)if(i==null||i.id<1||!ids.add(i.id))throw bad("方案内不得重复添加同一招生记录");
 }
 public Preview generate(String owner,Generate g){
  return generateForAgent(owner,g,profile(owner));
 }
 public Preview generateForAgent(String owner,Generate g,Profile p){
  validateRequest(g);validateProfile(p,true);
  if(g.profileVersion>0&&p.version!=g.profileVersion)throw conflict("档案已变更，请重新预览");
  List<Candidate> all=scored(owner,p,g,true);Map<Long,Candidate> byId=all.stream().collect(Collectors.toMap(c->c.id,c->c));
  Set<Long> excluded=new HashSet<>(g.excluded);List<Candidate> pool=all.stream().filter(c->engine.validate(c,p,excluded)==null&&SmartEngine.RISKS.contains(c.risk)).collect(Collectors.toList());
  List<Candidate> locked=new ArrayList<>(),invalid=new ArrayList<>();
  for(Item item:g.items)if(item.locked){
   Candidate c=byId.get(item.id);String why=c==null?"记录与当前省份或年份不匹配":engine.validate(c,p,excluded);
   if(why!=null){if(c==null){c=new Candidate();c.id=item.id;}c.warnings.add(why);invalid.add(c);}else{c.locked=true;c.manual=item.manual;locked.add(c);}
  }
  Preview out;
  if(g.replaceId!=null){
   Item target=g.items.stream().filter(i->i.id==g.replaceId).findFirst().orElseThrow(()->bad("替换项不在草稿"));
   if(target.locked)throw bad("请先解锁");
   Candidate previous=byId.get(target.id);if(previous==null)throw bad("原条目已失效，请使用重算预览");
   Set<Long> used=g.items.stream().map(i->i.id).collect(Collectors.toSet());Map<Long,Long> counts=g.items.stream().filter(i->i.id!=target.id&&byId.containsKey(i.id)).map(i->byId.get(i.id).schoolId).collect(Collectors.groupingBy(x->x,Collectors.counting()));
   Candidate replacement=pool.stream().filter(c->c.risk.equals(previous.risk)&&!used.contains(c.id)&&counts.getOrDefault(c.schoolId,0L)<g.schoolCap).min(SmartEngine.ORDER).orElseThrow(()->bad("同档无可替换候选，可调整偏好或同校上限"));
   out=new Preview();
   for(Item i:g.items){Candidate c=i.id==target.id?replacement:byId.get(i.id);if(c==null)throw bad("草稿存在失效项");c.locked=i.locked;c.manual=i.manual;out.items.add(c);}
   out.diff.put("replaced",Collections.singletonMap(""+target.id,replacement.id));
  }else{
   out=engine.select(pool,locked,g);
   // Insert locked entries at their exact user positions. Out-of-range sparse positions are rejected.
   for(int i=0;i<g.items.size();i++)if(g.items.get(i).locked&&byId.containsKey(g.items.get(i).id)&&locked.contains(byId.get(g.items.get(i).id))){
    if(i>out.items.size()){out.notices.add("候选不足，无法保留锁定位置，请处理缺额");invalid.add(byId.get(g.items.get(i).id));}
    else out.items.add(i,byId.get(g.items.get(i).id));
   }
   Set<Long> old=g.items.stream().map(i->i.id).collect(Collectors.toSet()),now=out.items.stream().map(c->c.id).collect(Collectors.toSet());
   out.diff.put("retained",now.stream().filter(old::contains).collect(Collectors.toList()));
   out.diff.put("removed",old.stream().filter(x->!now.contains(x)).collect(Collectors.toList()));
   out.diff.put("added",now.stream().filter(x->!old.contains(x)).collect(Collectors.toList()));
  }
  out.invalid=invalid;out.candidates=pool.size();out.profile=p;out.profileVersion=p.version;out.settings=g;
  if(p.prefer.values().stream().allMatch(List::isEmpty)&&!p.useAssessment)out.notices.add("基础推荐：未主动设置软性偏好时以档内分差为基础，收藏与查询仅在开启且有效时参与");
  if(pool.isEmpty())out.notices.add("当前2025样本、选科与硬条件下无自动候选；不会使用旧文理科或其他年份补齐");
  return out;
 }
 /** Assess an explicitly ordered draft using the same scoring and eligibility rules as save. */
 public Preview inspectDraft(String owner,Generate g,Profile p){
  validateRequest(g);validateProfile(p,true);
  List<Candidate> candidates=scored(owner,p,g,false);
  Map<Long,Candidate> byId=candidates.stream().collect(Collectors.toMap(c->c.id,c->c));
  Preview result=new Preview();
  result.profile=p;result.profileVersion=p.version;result.settings=g;
  Set<Long> excluded=new HashSet<>(g.excluded);
  for(Item i:g.items){
   Candidate c=byId.get(i.id);
   String reason=c==null?"记录不属于当前省份或科类":engine.validate(c,p,excluded);
   if(reason!=null){
    if(c==null){c=new Candidate();c.id=i.id;}
    c.warnings.add(reason);result.invalid.add(c);continue;
   }
   c.locked=i.locked;c.manual=i.manual;result.items.add(c);
  }
  result.requested=engine.quotas(g.k,g.risk);
  for(String risk:SmartEngine.RISKS){
   int actual=(int)result.items.stream().filter(c->risk.equals(c.risk)).count();
   result.actual.put(risk,actual);
   result.missing.put(risk,Math.max(0,result.requested.get(risk)-actual));
  }
  return result;
 }
 private ResponseStatusException conflict(String text){return new ResponseStatusException(HttpStatus.CONFLICT,text);}
 public List<Map<String,Object>> plans(String owner){return db.queryForList("SELECT id,name,version,updated_at FROM volunteer_plan WHERE owner=? ORDER BY updated_at DESC,id DESC",owner);}
 public Map<String,Object> plan(String owner,long id){
  List<Map<String,Object>> rows=db.queryForList("SELECT * FROM volunteer_plan WHERE id=? AND owner=?",id,owner);
  if(rows.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"方案不存在");
  Map<String,Object> row=rows.get(0);row.put("snapshot",decode((String)row.remove("snapshot_json"),Preview.class));row.put("excluded",decode((String)row.remove("excluded_json"),List.class));
  return row;
 }
 public Map<String,Object> save(String owner,Save s){
  return saveForAgent(owner,s,profile(owner));
 }
 public Map<String,Object> saveForAgent(String owner,Save s,Profile p){
  validateRequest(s);validateProfile(p,true);
  if(s.profileVersion!=p.version)throw conflict("档案已改变，请重新推荐并确认后保存");
  List<Candidate> all=scored(owner,p,s,false);Map<Long,Candidate> by=all.stream().collect(Collectors.toMap(c->c.id,c->c));Set<Long> excluded=new HashSet<>(s.excluded);
  if(s.items.size()>s.k)throw bad("草稿条数超过目标数");
  Preview snapshot=new Preview();snapshot.profile=p;snapshot.profileVersion=p.version;snapshot.settings=s;
  for(Item i:s.items){
   Candidate c=by.get(i.id);String reason=c==null?"不属于当前省份的2025录取记录":engine.validate(c,p,excluded);
   if(reason!=null)throw bad("记录"+i.id+"："+reason);
   if(!i.manual&&!SmartEngine.RISKS.contains(c.risk))throw bad("档外记录必须明确按手动加入");
   c.locked=i.locked;c.manual=i.manual;snapshot.items.add(c);
  }
  snapshot.requested=engine.quotas(s.k,s.risk);
  for(String r:SmartEngine.RISKS){int n=(int)snapshot.items.stream().filter(c->r.equals(c.risk)).count();snapshot.actual.put(r,n);snapshot.missing.put(r,Math.max(0,snapshot.requested.get(r)-n));}
  String name=s.name==null?"我的志愿方案":s.name.trim();if(name.isEmpty()||name.length()>100)throw bad("方案名称须为1至100字");
  Long id=tx.execute(status->{
   // Serialize with profile writers only for the short final commit, never during candidate computation.
   Long version=db.queryForObject("SELECT version FROM candidate_profile WHERE owner=? FOR UPDATE",Long.class,owner);
   if(version!=p.version)throw conflict("档案发生并发修改，请重新预览");
   long planId;
   if(s.id==null){db.update("INSERT INTO volunteer_plan(owner,name,snapshot_json,excluded_json) VALUES(?,?,?,?)",owner,name,encode(snapshot),encode(s.excluded));planId=db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);}
   else{
    if(db.update("UPDATE volunteer_plan SET name=?,snapshot_json=?,excluded_json=?,version=version+1,updated_at=CURRENT_TIMESTAMP WHERE id=? AND owner=? AND version=?",name,encode(snapshot),encode(s.excluded),s.id,owner,s.version)!=1)throw conflict("方案不存在或已被另一页面修改，请重新加载");
    planId=s.id;db.update("DELETE FROM volunteer_plan_item WHERE plan_id=?",planId);
   }
   for(int i=0;i<snapshot.items.size();i++){Candidate c=snapshot.items.get(i);db.update("INSERT INTO volunteer_plan_item(plan_id,admission_id,position_num,item_json,locked,manual_item) VALUES(?,?,?,?,?,?)",planId,c.id,i+1,encode(c),c.locked,c.manual);}
   return planId;
  });return plan(owner,id);
 }
 public Map<String,Object> copy(String owner,long id,String newName){
  Map<String,Object> old=plan(owner,id);String original=(String)old.get("name");String name=newName==null?original.substring(0,Math.min(97,original.length()))+" 副本":newName.trim();
  if(name.isEmpty()||name.length()>100)throw bad("方案名称无效");
  long newId=tx.execute(status->{
   db.update("INSERT INTO volunteer_plan(owner,name,snapshot_json,excluded_json) VALUES(?,?,?,?)",owner,name,encode(old.get("snapshot")),encode(old.get("excluded")));
   long n=db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
   db.update("INSERT INTO volunteer_plan_item(plan_id,admission_id,position_num,item_json,locked,manual_item) SELECT ?,admission_id,position_num,item_json,locked,manual_item FROM volunteer_plan_item WHERE plan_id=?",n,id);return n;
  });return plan(owner,newId);
 }
 public void delete(String owner,long id,long version){
  tx.execute(status->{if(db.update("DELETE FROM volunteer_plan WHERE owner=? AND id=? AND version=?",owner,id,version)!=1)throw conflict("方案不存在或版本已变化");
   db.update("DELETE FROM volunteer_plan_item WHERE plan_id=?",id);return null;});
 }
 public void rename(String owner,long id,String name,long version){
  if(name==null||name.trim().isEmpty()||name.length()>100)throw bad("方案名称无效");
  if(db.update("UPDATE volunteer_plan SET name=?,version=version+1,updated_at=CURRENT_TIMESTAMP WHERE id=? AND owner=? AND version=?",name.trim(),id,owner,version)!=1)throw conflict("方案不存在或版本已变化");
 }
 public Map<String,Object> compare(String owner,long a,long b){
  Map<String,Object> left=plan(owner,a),right=plan(owner,b);Preview x=(Preview)left.get("snapshot"),y=(Preview)right.get("snapshot");
  Map<Long,Integer> px=new LinkedHashMap<>(),py=new LinkedHashMap<>();for(int i=0;i<x.items.size();i++)px.put(x.items.get(i).id,i+1);for(int i=0;i<y.items.size();i++)py.put(y.items.get(i).id,i+1);
  Map<String,Object> out=new LinkedHashMap<>();out.put("left",left);out.put("right",right);out.put("common",px.keySet().stream().filter(py::containsKey).collect(Collectors.toList()));
  out.put("onlyLeft",px.keySet().stream().filter(id->!py.containsKey(id)).collect(Collectors.toList()));out.put("onlyRight",py.keySet().stream().filter(id->!px.containsKey(id)).collect(Collectors.toList()));
  out.put("positionChanges",px.keySet().stream().filter(id->py.containsKey(id)&&!px.get(id).equals(py.get(id))).map(id->Arrays.asList(id,px.get(id),py.get(id))).collect(Collectors.toList()));
  out.put("leftMetrics",metrics(x));out.put("rightMetrics",metrics(y));out.put("profileDifferent",!encode(x.profile).equals(encode(y.profile)));return out;
 }
 private Map<String,Object> metrics(Preview p){Map<String,Object> out=new LinkedHashMap<>();out.put("schools",p.items.stream().map(c->c.schoolId).distinct().count());out.put("risk",p.actual);out.put("majorHits",p.items.stream().filter(c->c.dimensions.getOrDefault("major",0.)>0).count());out.put("regionHits",p.items.stream().filter(c->c.dimensions.getOrDefault("region",0.)>0).count());return out;}
 /** Resolve a manual record to exact 2025 alternatives, never guess among groups/campuses. */
 public List<Candidate> resolve(String owner,long admissionId){
  Profile p=profile(owner);validateProfile(p,true);long id=admissionId>=1000000000L?admissionId-1000000000L:admissionId;
  List<Long> relation=db.queryForList("SELECT school_major_id FROM gaokao_admission WHERE id=?",Long.class,id);if(relation.isEmpty())return Collections.emptyList();
  Generate g=new Generate();return scored(owner,p,g,false).stream().filter(c->c.relationId==relation.get(0)&&engine.validate(c,p,Collections.emptySet())==null).collect(Collectors.toList());
 }
 public List<Candidate> resolveRelation(String owner,long relationId){
  Profile p=profile(owner);validateProfile(p,true);return scored(owner,p,new Generate(),false).stream().filter(c->c.relationId==relationId&&engine.validate(c,p,Collections.emptySet())==null).collect(Collectors.toList());
 }
 public List<Map<String,Object>> favoriteDetails(String owner,long favoriteId){
  List<Map<String,Object>> rows=db.queryForList("SELECT object_type,object_id FROM user_favorite WHERE owner=? AND id=?",owner,favoriteId);
  if(rows.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"收藏不存在");
  String type=(String)rows.get(0).get("object_type");String field="school".equals(type)?"a.school_id":"major".equals(type)?"a.major_id":"a.school_major_id";
  return db.queryForList("SELECT s.school_name,sm.admission_name,pv.province_name,a.batch,a.major_group,a.source_url FROM gaokao_admission a JOIN school s ON s.id=a.school_id JOIN school_major sm ON sm.id=a.school_major_id JOIN province pv ON pv.id=a.province_id WHERE a.data_year=2025 AND "+field+"=? ORDER BY s.school_name,sm.admission_name,a.id LIMIT 100",rows.get(0).get("object_id"));
 }
}
