package com.lyh.collegenavigation.recommendation;
import com.lyh.collegenavigation.config.SmartRules;
import static com.lyh.collegenavigation.recommendation.SmartTypes.*;
import com.lyh.collegenavigation.service.VolunteerService;
import java.util.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.stream.*;
import org.springframework.stereotype.Component;

/** Pure deterministic filtering/scoring/selection. No database or user-specific cache. */
@Component
public class SmartEngine {
 public static final List<String> RISKS=Arrays.asList("REACH","MATCH","SAFE");
 public static final Set<String> DIMS=new LinkedHashSet<>(Arrays.asList("province","city","major","category","tags","ownership"));
 private static final List<String> SCORES=Arrays.asList("major","region","tags","score","assessment","ownership");
 private final SmartRules rules;
 public SmartEngine(SmartRules rules){this.rules=rules;}
 public String risk(int d){return d<rules.getReachMin()?"OUTSIDE":d<rules.getMatchMin()?"REACH":d<rules.getSafeMin()?"MATCH":d<=rules.getSafeMax()?"SAFE":"RESERVE";}
 public double target(String r){return "REACH".equals(r)?-5:"MATCH".equals(r)?7:20;}
 public static String norm(String s){return s==null?"":s.trim().replaceAll("(市|省|壮族自治区|回族自治区|维吾尔自治区|自治区)$","");}
 public static boolean has(Map<String,List<String>> m,String dim,String value){
  return value!=null&&m.getOrDefault(dim,Collections.emptyList()).stream().anyMatch(s->norm(s).equals(norm(value)));
 }
 public static boolean active(Map<String,List<String>> m,String...dims){for(String d:dims)if(!m.getOrDefault(d,Collections.emptyList()).isEmpty())return true;return false;}
 public static Set<String> values(Candidate c,String d){
  if("province".equals(d))return Collections.singleton(norm(c.province));
  if("city".equals(d))return Collections.singleton(norm(c.city));
  if("major".equals(d))return Collections.singleton(""+c.majorId);
  if("category".equals(d))return Collections.singleton(norm(c.category));
  if("tags".equals(d))return new HashSet<>(c.tags);
  if("ownership".equals(d))return Collections.singleton(norm(c.ownership));
  if("school".equals(d))return Collections.singleton(""+c.schoolId);
  if("relation".equals(d))return Collections.singleton(""+c.relationId);
  return Collections.emptySet();
 }
 public String validate(Candidate c,Profile p,Set<Long> excluded){
  if(c.year!=2025)return "仅支持2025录取记录";
  if(c.minScore<0||c.minScore>750)return "最低分缺失或异常";
  if(!Objects.equals(c.track,"物理".equals(p.firstSubject)?"PHYSICS":"HISTORY"))return "首选科目不匹配";
  int option=VolunteerService.subjectOption(p.firstSubject+String.join("",p.secondarySubjects));
  if(c.mask<1||c.mask>4095||(c.mask&(1<<(option-1)))==0)return "选科规则不匹配或未知";
  if(c.batch==null||c.batch.trim().isEmpty())return "批次缺失，无法核实普通招生资格";
  if(c.batch.matches(".*(提前|艺术|体育).*"))return "提前或艺术体育批次需额外资格";
  if(excluded.contains(c.id))return "本方案已移除";
  if((c.major+" "+c.batch+" "+c.group).matches(".*(专项|定向|预科|军队|公安|公费|优师|免费师范|地方免费|特殊类型).*"))return "需要额外资格的特殊计划暂不自动纳入";
  for(String d:DIMS){
   Set<String> v=values(c,d);
   List<String> required=p.must.getOrDefault(d,Collections.emptyList()),denied=p.exclude.getOrDefault(d,Collections.emptyList());
   if(!required.isEmpty()&&required.stream().noneMatch(x->v.contains(norm(x))))return "不满足必须条件："+d;
   if(!denied.isEmpty()&&v.stream().allMatch(String::isEmpty))return "无法确认排除条件："+d;
   if(denied.stream().anyMatch(x->v.contains(norm(x))))return "命中排除条件："+d;
  }
  return null;
 }
 public static Map<String,Double> history(List<Map<String,Object>> rows,LocalDate today){
  Map<String,Integer> daily=new HashMap<>();Map<String,Double> result=new HashMap<>();
  for(Map<String,Object> row:rows){
   LocalDate day=(LocalDate)row.get("day");long age=ChronoUnit.DAYS.between(day,today);
   double weight=age<0||age>=30?0:age<3?1:age<7?.8:age<14?.5:.3;
   @SuppressWarnings("unchecked") Map<String,List<String>> objects=(Map<String,List<String>>)row.get("objects");
   if(weight==0)continue;
   objects.forEach((type,ids)->new HashSet<>(ids).forEach(id->{
    String key=type+":"+norm(id),dailyKey=day+":"+key;
    int count=daily.getOrDefault(dailyKey,0);daily.put(dailyKey,count+1);
    if(count<3)result.merge(key,weight,Double::sum);
   }));
  }return result;
 }
 public Candidate score(Candidate c,Profile p,Map<String,Double> assessment,Map<String,Set<String>> favorites,Map<String,Double> history,String strategy,Map<String,String> categories){
  List<Double> w=rules.getWeights().get(strategy);if(w==null||w.size()!=6)throw bad("未知推荐策略");
  c.difference=p.score-c.minScore;c.risk=risk(c.difference);c.distance=Math.abs(c.difference-target(c.risk));
  c.dimensions.clear();c.reasons.clear();c.warnings.clear();
  double major=has(p.prefer,"major",""+c.majorId)||has(p.prefer,"category",c.category)?100:0;
  if(major==0&&c.category!=null&&p.prefer.getOrDefault("major",Collections.emptyList()).stream().anyMatch(id->c.category.equals(categories.get(id))))major=70;
  if(major==0&&c.category!=null){Set<String> wanted=new HashSet<>(p.prefer.getOrDefault("category",Collections.emptyList()));
   for(String id:p.prefer.getOrDefault("major",Collections.emptyList()))if(categories.get(id)!=null)wanted.add(categories.get(id));
   if(wanted.stream().anyMatch(x->rules.getRelated().getOrDefault(x,Collections.emptyList()).contains(c.category)))major=40;
  }
  double region=has(p.prefer,"city",c.city)?100:has(p.prefer,"province",c.province)?(active(p.prefer,"city")?70:100):0;
  double tags=c.tags.stream().anyMatch(t->has(p.prefer,"tags",t))?100:0;
  double interest=0;int count=0;
  if(c.interestCodes!=null)for(char code:c.interestCodes.toCharArray())if(assessment.containsKey(""+code)){interest+=assessment.get(""+code);count++;}
  if(count>0)interest/=count;
  double ownership=has(p.prefer,"ownership",c.ownership)?100:0;
  double[] v={major,region,tags,Math.max(0,100-4*c.distance),interest,ownership};
  boolean[] enabled={active(p.prefer,"major","category"),active(p.prefer,"province","city"),active(p.prefer,"tags"),true,p.useAssessment&&!assessment.isEmpty(),active(p.prefer,"ownership")};
  double sum=0,weight=0;
  for(int i=0;i<6;i++){c.dimensions.put(SCORES.get(i),v[i]);if(enabled[i]){sum+=v[i]*w.get(i);weight+=w.get(i);}}
  boolean school=favorites.getOrDefault("school",Collections.emptySet()).contains(""+c.schoolId),maj=favorites.getOrDefault("major",Collections.emptySet()).contains(""+c.majorId);
  double fscore=favorites.getOrDefault("relation",Collections.emptySet()).contains(""+c.relationId)?100:school&&maj?90:maj?75:school?60:c.category!=null&&favorites.getOrDefault("major",Collections.emptySet()).stream().anyMatch(id->c.category.equals(categories.get(id)))?40:0;
  double hscore=0;
  for(String dim:Arrays.asList("school","major","relation","category","province","city","tags"))for(String value:values(c,dim))hscore=Math.max(hscore,100*Math.min(1,history.getOrDefault(dim+":"+value,0.)/3));
  int f=p.useFavorites&&!favorites.values().stream().allMatch(Set::isEmpty)?7:0,h=p.useHistory&&!history.isEmpty()?3:0;
  c.dimensions.put("favorites",fscore);c.dimensions.put("history",hscore);
  c.score=((100-f-h)*(weight>0?sum/weight:0)+f*fscore+h*hscore)/100;
  if(major>0)c.reasons.add("专业偏好命中："+(major==100?"精确专业或大类":major==70?"同类专业":"维护的相近大类规则"));
  if(region>0)c.reasons.add("地区偏好命中："+(region==100?(c.city==null?c.province:c.city):c.province));
  if(tags>0)c.reasons.add("院校标签命中");
  if(enabled[4]&&count>0)c.reasons.add("六维兴趣关联："+c.interestCodes);
  if(f>0&&fscore>0)c.reasons.add("本人收藏命中");
  if(h>0&&hscore>0)c.reasons.add("近30天主动查询命中");
  c.reasons.add("2025历史分差 "+c.difference+" 分");
  if(c.reasons.size()>3)c.reasons=new ArrayList<>(c.reasons.subList(0,3));
  if(c.category==null)c.warnings.add("专业大类未映射，不给相关偏好加分");
  if(enabled[4]&&count==0)c.warnings.add("缺少兴趣映射，不给兴趣加分");
  if(c.city==null)c.warnings.add("城市未核实");
  return c;
 }
 public Map<String,Integer> quotas(int k,String risk){
  if(k<1||k>100)throw bad("目标条数须在1至100");
  List<Double> ratios=rules.getRatios().get(risk);if(ratios==null||ratios.size()!=3||Math.abs(ratios.stream().mapToDouble(x->x).sum()-1)>0.00001)throw bad("未知风险偏好或无效配额");
  Map<String,Integer> out=new LinkedHashMap<>();List<Integer> order=new ArrayList<>(Arrays.asList(1,2,0));int used=0;
  for(int i=0;i<3;i++){int n=(int)Math.floor(k*ratios.get(i));out.put(RISKS.get(i),n);used+=n;}
  order.sort(Comparator.<Integer>comparingDouble(i->-(k*ratios.get(i)-Math.floor(k*ratios.get(i)))).thenComparingInt(i->i==1?0:i==2?1:2));
  for(int i=0;i<k-used;i++){String key=RISKS.get(order.get(i));out.put(key,out.get(key)+1);}return out;
 }
 public static final Comparator<Candidate> ORDER=Comparator.<Candidate>comparingDouble(c->-c.score).thenComparingDouble(c->c.distance).thenComparingLong(c->c.id);
 public Preview select(List<Candidate> candidates,List<Candidate> locked,Generate g){
  if(g.schoolCap<1||g.schoolCap>100)throw bad("同校上限须在1至100");
  Preview out=new Preview();out.requested=quotas(g.k,g.risk);
  if(locked.size()>g.k)throw bad("目标条数不能小于锁定条数");
  Map<Long,Integer> schoolCounts=new HashMap<>();Set<Long> ids=new HashSet<>();
  Map<String,PriorityQueue<Candidate>> queues=new HashMap<>();
  for(String r:RISKS){out.actual.put(r,0);queues.put(r,new PriorityQueue<>(ORDER));}
  for(Candidate c:locked){ids.add(c.id);schoolCounts.merge(c.schoolId,1,Integer::sum);if(RISKS.contains(c.risk))out.actual.merge(c.risk,1,Integer::sum);}
  for(Candidate c:candidates)if(!ids.contains(c.id)&&queues.containsKey(c.risk))queues.get(c.risk).add(c);
  // If locks overfill one quota, apportion remaining slots across outstanding needs.
  int remaining=g.k-locked.size(),needs=0;
  Map<String,Integer> wanted=new HashMap<>();
  for(String r:RISKS){int n=Math.max(0,out.requested.get(r)-out.actual.get(r));wanted.put(r,n);needs+=n;}
  if(needs>remaining){final int total=needs;int allocated=0;Map<String,Double> rem=new HashMap<>();
   for(String r:RISKS){double share=remaining*(double)wanted.get(r)/total;wanted.put(r,(int)share);allocated+=(int)share;rem.put(r,share-(int)share);}
   List<String> order=new ArrayList<>(Arrays.asList("MATCH","SAFE","REACH"));order.sort(Comparator.comparingDouble(r->-rem.get(r)));
   for(int i=0;i<remaining-allocated;i++)wanted.merge(order.get(i),1,Integer::sum);
   out.notices.add("锁定项超出部分档位配额，剩余位置已按未满足需求分配");
  }
  List<Candidate> chosen=new ArrayList<>();Set<String> pending=new HashSet<>(RISKS);
  while(!pending.isEmpty()){
   String r=pending.stream().min(Comparator.<String>comparingDouble(x->wanted.get(x)==0?Double.POSITIVE_INFINITY:queues.get(x).stream().filter(c->schoolCounts.getOrDefault(c.schoolId,0)<g.schoolCap).count()/(double)wanted.get(x)).thenComparingInt(x->Arrays.asList("MATCH","SAFE","REACH").indexOf(x))).get();
   pending.remove(r);int need=wanted.get(r);PriorityQueue<Candidate> q=queues.get(r);
   while(need>0&&!q.isEmpty()){Candidate c=q.poll();if(schoolCounts.getOrDefault(c.schoolId,0)>=g.schoolCap)continue;chosen.add(c);ids.add(c.id);schoolCounts.merge(c.schoolId,1,Integer::sum);out.actual.merge(r,1,Integer::sum);need--;}
  }
  if(g.crossFill&&chosen.size()+locked.size()<g.k){
   List<Candidate> extra=candidates.stream().filter(c->!ids.contains(c.id)&&RISKS.contains(c.risk)).sorted(ORDER).collect(Collectors.toList());
   for(Candidate c:extra){if(chosen.size()+locked.size()>=g.k)break;if(schoolCounts.getOrDefault(c.schoolId,0)>=g.schoolCap)continue;chosen.add(c);ids.add(c.id);schoolCounts.merge(c.schoolId,1,Integer::sum);out.actual.merge(c.risk,1,Integer::sum);}
  }
  chosen.sort(Comparator.<Candidate>comparingInt(c->RISKS.indexOf(c.risk)).thenComparing(ORDER));
  out.items.addAll(chosen);
  for(String r:RISKS){out.missing.put(r,Math.max(0,out.requested.get(r)-out.actual.get(r)));if(out.missing.get(r)>0)out.notices.add(r+"缺额：候选数量、硬条件或同校上限限制");}
  return out;
 }
}
