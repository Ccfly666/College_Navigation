package com.lyh.collegenavigation;
import com.lyh.collegenavigation.service.VolunteerService;
import com.lyh.collegenavigation.config.*;
import com.lyh.collegenavigation.controller.*;
import com.lyh.collegenavigation.recommendation.*;
import static com.lyh.collegenavigation.recommendation.SmartTypes.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.time.*;
import java.util.stream.*;
class SmartEngineTest {
 SmartEngine e=new SmartEngine(new SmartRules());
 Profile profile(){Profile p=new Profile();p.province="贵州";p.score=580;p.firstSubject="物理";p.secondarySubjects=Arrays.asList("化学","生物");return p;}
 Candidate c(long id,int score){Candidate c=new Candidate();c.id=id;c.identity="record"+id;c.schoolId=id;c.majorId=1;c.relationId=id;c.year=2025;c.track="PHYSICS";c.mask=4095;c.minScore=score;c.batch="本科批";c.major="软件工程";c.category="计算机类";c.city="成都";c.province="四川";return c;}
 Candidate score(Candidate c,Profile p,String strategy){return e.score(c,p,Collections.emptyMap(),Collections.emptyMap(),Collections.emptyMap(),strategy,Collections.singletonMap("1","计算机类"));}
 @Test void allRiskBoundaries(){int[] minimum={596,595,581,580,566,565,545,544};String[] expected={"OUTSIDE","REACH","REACH","MATCH","MATCH","SAFE","SAFE","RESERVE"};for(int i=0;i<minimum.length;i++)assertEquals(expected[i],e.risk(580-minimum[i]));}
 @Test void twelveCombinationsAndInvalidMasks(){
  String[][] seconds={{"化学","生物"},{"化学","政治"},{"化学","地理"},{"生物","政治"},{"生物","地理"},{"地理","政治"}};
  for(String first:Arrays.asList("物理","历史"))for(String[] pair:seconds){Profile p=profile();p.firstSubject=first;p.secondarySubjects=Arrays.asList(pair);Candidate c=c(1,570);c.track=first.equals("物理")?"PHYSICS":"HISTORY";
   int option=com.lyh.collegenavigation.service.VolunteerService.subjectOption(first+String.join("",pair));c.mask=1<<(option-1);assertNull(e.validate(c,p,Collections.emptySet()));
   for(int mask:new int[]{0,-1,4096,4095^c.mask}){c.mask=mask;assertNotNull(e.validate(c,p,Collections.emptySet()));}
  }
 }
 @Test void hardUnknownAndLegacyAreRejected(){Profile p=profile();Candidate c=c(1,570);c.year=2023;assertNotNull(e.validate(c,p,Collections.emptySet()));c.year=2025;c.track="SCIENCE";assertNotNull(e.validate(c,p,Collections.emptySet()));c.track="PHYSICS";p.must.put("city",Arrays.asList("成都"));c.city=null;assertNotNull(e.validate(c,p,Collections.emptySet()));}
 @Test void suppliedStrategyExampleReversesOrder(){
  Profile p=profile();p.prefer.put("major",Arrays.asList("1"));p.prefer.put("city",Arrays.asList("成都"));p.prefer.put("province",Arrays.asList("四川"));
  Candidate a=c(1,573);a.city="绵阳";Candidate b=c(2,573);b.majorId=2;
  score(a,p,"COMPOSITE");score(b,p,"COMPOSITE");assertEquals(92.5,a.score,.0001);assertEquals(85,b.score,.0001);assertTrue(a.score>b.score);
  score(a,p,"REGION");score(b,p,"REGION");assertEquals(80.7142857,a.score,.0001);assertEquals(93.5714286,b.score,.0001);assertTrue(b.score>a.score);
 }
 @Test void noPreferencesAndMissingMetadataStayFinite(){
  Profile p=profile();Candidate c=score(c(1,573),p,"COMPOSITE");assertEquals(100,c.score,.0001);
  p.prefer.put("category",Arrays.asList("计算机类"));c.category=null;score(c,p,"COMPOSITE");assertEquals(100*15./45,c.score,.0001);
 }
 @Test void behavioralContributionNeverInflatesBeyondCaps(){
  Profile p=profile();Candidate c=c(1,580);p.useFavorites=true;p.useHistory=true;Map<String,Set<String>> f=Collections.singletonMap("relation",Collections.singleton("1"));
  e.score(c,p,Collections.emptyMap(),f,Collections.singletonMap("relation:1",100.),"COMPOSITE",Collections.emptyMap());
  assertEquals(.9*72+10,c.score,.0001);assertEquals(100,c.dimensions.get("history"));assertEquals("MATCH",c.risk);
 }
 @Test void historyNaturalDayDecayAndDailyCap(){
  LocalDate now=LocalDate.of(2026,12,21);Map<String,Double> expected=new LinkedHashMap<>();int[] days={0,2,3,6,7,13,14,29,30};double[] weights={1,1,.8,.8,.5,.5,.3,.3,0};
  List<Map<String,Object>> rows=new ArrayList<>();
  for(int i=0;i<days.length;i++)for(int n=0;n<5;n++){Map<String,Object> row=new HashMap<>();row.put("day",now.minusDays(days[i]));row.put("objects",Collections.singletonMap("major",Arrays.asList(""+i,""+i)));rows.add(row);expected.put("major:"+i,3*weights[i]);}
  Map<String,Double> actual=SmartEngine.history(rows,now);for(String key:expected.keySet())assertEquals(expected.get(key),actual.getOrDefault(key,0.),.00001);
 }
 @Test void largestRemaindersAlwaysSumK(){for(int k=1;k<=100;k++)for(String r:Arrays.asList("BALANCED","CONSERVATIVE","AGGRESSIVE"))assertEquals(k,e.quotas(k,r).values().stream().mapToInt(x->x).sum());assertEquals(Arrays.asList(2,1,1),Arrays.asList(e.quotas(4,"BALANCED").get("MATCH"),e.quotas(4,"BALANCED").get("SAFE"),e.quotas(4,"BALANCED").get("REACH")));}
 @Test void schoolDiversityAndDeterministicDeficits(){
  Profile p=profile();List<Candidate> pool=new ArrayList<>();for(int i=0;i<90;i++){Candidate c=c(i+1,new int[]{585,573,560}[i%3]);c.schoolId=i/3;pool.add(score(c,p,"COMPOSITE"));}
  Generate g=new Generate();Preview out=e.select(pool,Collections.emptyList(),g);assertEquals(20,out.items.size());assertEquals(5,out.actual.get("REACH"));assertEquals(10,out.actual.get("MATCH"));assertEquals(5,out.actual.get("SAFE"));
  assertTrue(out.items.stream().collect(Collectors.groupingBy(c->c.schoolId,Collectors.counting())).values().stream().allMatch(n->n<=3));
  List<Long> ids=out.items.stream().map(c->c.id).collect(Collectors.toList());Collections.reverse(pool);assertEquals(ids,e.select(pool,Collections.emptyList(),g).items.stream().map(c->c.id).collect(Collectors.toList()));
  for(Candidate c:pool)c.schoolId=1;out=e.select(pool,Collections.emptyList(),g);assertEquals(3,out.items.size());assertTrue(out.missing.values().stream().mapToInt(x->x).sum()>0);
 }
 @Test void constrainedBucketIsAllocatedBeforeAbundantBucket(){
  Profile p=profile();Candidate reach=score(c(1,585),p,"COMPOSITE"),match=score(c(2,573),p,"COMPOSITE"),other=score(c(3,573),p,"COMPOSITE");reach.schoolId=1;match.schoolId=1;other.schoolId=2;
  Generate g=new Generate();g.k=2;g.risk="AGGRESSIVE";g.schoolCap=1;Preview out=e.select(Arrays.asList(match,reach,other),Collections.emptyList(),g);
  assertEquals(1,out.actual.get("REACH"));assertEquals(1,out.actual.get("MATCH"));assertTrue(out.items.stream().anyMatch(c->c.id==3));
 }
}
