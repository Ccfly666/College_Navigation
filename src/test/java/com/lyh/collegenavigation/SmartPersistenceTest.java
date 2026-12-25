package com.lyh.collegenavigation;
import com.lyh.collegenavigation.config.*;
import com.lyh.collegenavigation.controller.*;
import com.lyh.collegenavigation.recommendation.*;
import com.lyh.collegenavigation.config.*;
import com.lyh.collegenavigation.controller.*;
import com.lyh.collegenavigation.dto.*;
import com.lyh.collegenavigation.mapper.*;
import com.lyh.collegenavigation.mq.*;
import com.lyh.collegenavigation.security.*;
import com.lyh.collegenavigation.service.*;
import com.lyh.collegenavigation.service.NewGaokaoPolicy;
import static com.lyh.collegenavigation.recommendation.SmartTypes.*;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.*;
import java.util.*;
import java.math.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SmartPersistenceTest {
 JdbcTemplate db;SmartService service;RechargeService recharge;List<Candidate> candidates;
 @BeforeEach void init()throws Exception{
  DriverManagerDataSource ds=new DriverManagerDataSource("jdbc:h2:mem:smart_"+UUID.randomUUID()+";MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=USER","sa","");
  db=new JdbcTemplate(ds);DataSourceTransactionManager manager=new DataSourceTransactionManager(ds);
  for(String sql:new String(Files.readAllBytes(Paths.get("database/migration/V20261221_07__smart_volunteer.sql")),java.nio.charset.StandardCharsets.UTF_8).split(";"))if(!sql.trim().isEmpty())db.execute(sql);
  db.execute("CREATE TABLE user(username VARCHAR(100) PRIMARY KEY,money DECIMAL(14,2))");db.update("INSERT INTO user VALUES('a',100),('b',0)");
  db.execute("CREATE TABLE wallet_transaction(id BIGINT AUTO_INCREMENT PRIMARY KEY,username VARCHAR(100),transaction_type VARCHAR(30),amount DECIMAL(14,2),balance_before DECIMAL(14,2),balance_after DECIMAL(14,2),business_id VARCHAR(100),request_key VARCHAR(80),note VARCHAR(200),created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,UNIQUE(username,transaction_type,request_key))");
  db.execute("CREATE TABLE major(id INT PRIMARY KEY,major_name VARCHAR(100))");db.update("INSERT INTO major VALUES(1,'软件工程')");
  db.execute("CREATE TABLE school(id INT PRIMARY KEY,school_name VARCHAR(100))");
  db.execute("CREATE TABLE school_major(id INT PRIMARY KEY,school_id INT,major_id INT,admission_name VARCHAR(100),notes VARCHAR(512))");
  db.execute("CREATE TABLE gaokao_school_profile(school_id INT PRIMARY KEY,city VARCHAR(100))");
  SmartRepository repo=spy(new SmartRepository(db));Map<String,Object> cat=new HashMap<>();cat.put("provinces",Arrays.asList("贵州","四川"));cat.put("cities",Arrays.asList("成都市"));cat.put("categories",Arrays.asList("计算机类"));cat.put("majors",Collections.singletonList(Collections.singletonMap("id",1)));
  doReturn(cat).when(repo).catalog();candidates=new ArrayList<>();for(int i=1;i<=90;i++){Candidate c=new Candidate();c.id=i;c.schoolId=(i-1)/3;c.majorId=1;c.relationId=i;c.identity="r"+i;c.year=2025;c.batch="本科批";c.major="软件工程";c.track="PHYSICS";c.mask=4095;c.minScore=new int[]{585,573,560}[(i-1)%3];candidates.add(c);}
  doAnswer(i->candidates).when(repo).candidates(any(Profile.class),anyBoolean(),anyList());
  service=new SmartService(repo,new SmartEngine(new SmartRules()),new ObjectMapper(),new NewGaokaoPolicy(new ObjectMapper()),manager);
  WalletService wallet=new WalletService(db,manager);recharge=new RechargeService(db,wallet,manager);
 }
 Profile profile(){Profile p=new Profile();p.province="贵州";p.score=580;p.firstSubject="物理";p.secondarySubjects=Arrays.asList("化学","生物");return p;}
 Save input(Preview p){Save s=new Save();s.name="方案A";s.profileVersion=p.profileVersion;for(Candidate c:p.items){Item i=new Item();i.id=c.id;i.locked=c.locked;i.manual=c.manual;s.items.add(i);}return s;}
 @Test void profileVersionAndIllegalSubjects(){
  Profile p=service.saveProfile("a",profile());assertEquals(1,p.version);assertThrows(Exception.class,()->service.saveProfile("a",profile()));
  p.firstSubject="理科";assertThrows(Exception.class,()->service.saveProfile("a",p));assertThrows(Exception.class,()->service.generate("b",new Generate()));
 }
 @Test void demoAnnotationPersistsAcrossProfileEdits(){
  Profile p=profile();p.demoData=true;p.demoScenario="演示测试 · 计算机探索";p=service.saveProfile("a",p);
  assertTrue(p.demoData);assertEquals("演示测试 · 计算机探索",p.demoScenario);p.score=600;
  service.saveProfile("a",p);assertTrue(service.profile("a").demoData);assertEquals(600,service.profile("a").score);
 }
 @Test void planOwnershipOptimisticVersionAndSnapshots(){
  service.saveProfile("a",profile());Preview preview=service.generate("a",new Generate());Map<String,Object> a=service.save("a",input(preview));long id=((Number)a.get("id")).longValue();assertEquals(20,((Preview)a.get("snapshot")).items.size());
  assertThrows(Exception.class,()->service.plan("b",id));
  Save change=input(preview);change.id=id;change.version=1;change.name="重命名";service.save("a",change);assertThrows(Exception.class,()->service.save("a",change));
  Profile p=service.profile("a");p.score=590;service.saveProfile("a",p);assertEquals(580,((Preview)service.plan("a",id).get("snapshot")).profile.score);
  assertThrows(Exception.class,()->service.save("a",input(preview)));Map<String,Object> copy=service.copy("a",id,null);assertNotEquals(id,copy.get("id"));assertEquals(20,((Preview)copy.get("snapshot")).items.size());assertNotNull(service.compare("a",id,((Number)copy.get("id")).longValue()).get("common"));
  String longName=String.join("",Collections.nCopies(100,"长"));service.rename("a",id,longName,2);assertEquals(100,((String)service.copy("a",id,null).get("name")).length());
 }
 @Test void locksKeepPositionsAndReplacementOnlyOne(){
  service.saveProfile("a",profile());Preview p=service.generate("a",new Generate());Generate g=new Generate();Save saved=input(p);g.items=saved.items;
  for(int i:new int[]{1,4,9})g.items.get(i).locked=true;Preview next=service.generate("a",g);for(int i:new int[]{1,4,9})assertEquals(p.items.get(i).id,next.items.get(i).id);
  g.replaceId=g.items.get(0).id;Preview replaced=service.generate("a",g);assertNotEquals(p.items.get(0).id,replaced.items.get(0).id);for(int i=1;i<p.items.size();i++)assertEquals(p.items.get(i).id,replaced.items.get(i).id);
 }
 @Test void saveRechecksHardConditionsAndDoesNotTrustScores(){
  service.saveProfile("a",profile());Preview p=service.generate("a",new Generate());Save s=input(p);candidates.stream().filter(c->c.id==s.items.get(0).id).findFirst().get().mask=0;
  assertThrows(Exception.class,()->service.save("a",s));assertTrue(service.plans("a").isEmpty());
 }
 @Test void dailyEventsRetryAndDisabledHistory(){
  Profile p=profile();p.useHistory=true;service.saveProfile("a",p);Event e=new Event();e.requestKey="unique_query";e.objects.put("major",Arrays.asList("1"));service.record("a",e);service.record("a",e);assertEquals(1,service.history("a").size());assertTrue(service.history("b").isEmpty());
  e.objects.put("province",Arrays.asList("四川"));assertThrows(Exception.class,()->service.record("a",e));
  p=service.profile("a");p.useHistory=false;service.saveProfile("a",p);e.requestKey="disabled_query";service.record("a",e);assertEquals(1,service.history("a").size());service.deleteHistory("a",null);assertTrue(service.history("a").isEmpty());
 }
 @Test void assessmentDemoRejectedAndRealScoresStored(){
  Assessment a=new Assessment();a.demo=true;a.answers=new int[124];Arrays.fill(a.answers,1);assertThrows(Exception.class,()->service.saveAssessment("a",a));
  a.demo=false;assertEquals(100.,service.saveAssessment("a",a).get("I"));assertNotEquals(service.profile("a").version,0);
 }
 @Test void pendingRechargeHasNoCreditAndAdminApprovalIsIdempotent()throws Exception{
  Map<String,Object> r=recharge.submit("a",new BigDecimal("12.30"),"WECHAT","same_request");long id=((Number)r.get("id")).longValue();assertEquals(new BigDecimal("100.00"),db.queryForObject("SELECT money FROM user WHERE username='a'",BigDecimal.class));
  assertEquals(id,((Number)recharge.submit("a",new BigDecimal("12.3"),"WECHAT","same_request").get("id")).longValue());assertThrows(Exception.class,()->recharge.submit("a",new BigDecimal("13"),"WECHAT","same_request"));
  ExecutorService pool=Executors.newFixedThreadPool(5);try{List<Future<?>> fs=new ArrayList<>();for(int i=0;i<10;i++)fs.add(pool.submit(()->recharge.review("admin",id,true)));for(Future<?> f:fs)f.get(10,TimeUnit.SECONDS);}finally{pool.shutdownNow();}
  assertEquals(new BigDecimal("112.30"),db.queryForObject("SELECT money FROM user WHERE username='a'",BigDecimal.class));assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM wallet_transaction",Integer.class));assertThrows(Exception.class,()->recharge.review("admin",id,false));
 }
 @Test void rejectedRechargeNeverCredits(){
  long id=((Number)recharge.submit("b",BigDecimal.ONE,"ALIPAY","reject_request").get("id")).longValue();recharge.review("admin",id,false);assertEquals(new BigDecimal("0.00"),db.queryForObject("SELECT money FROM user WHERE username='b'",BigDecimal.class));
 }
 @Test void eightLocksLeaveExactRemainingQuotas(){
  service.saveProfile("a",profile());Preview p=service.generate("a",new Generate());Generate g=new Generate();g.items=input(p).items;
  for(int i:new int[]{0,1,5,6,7,8,15,16})g.items.get(i).locked=true;
  Preview next=service.generate("a",g);int[] needed={3,6,3};int index=0;
  for(String r:SmartEngine.RISKS)assertEquals(needed[index++],next.items.stream().filter(c->!c.locked&&r.equals(c.risk)).count());
  for(int i:new int[]{0,1,5,6,7,8,15,16})assertEquals(p.items.get(i).id,next.items.get(i).id);
 }
 @Test void invalidLocksAreReportedWithoutReplacement(){
  service.saveProfile("a",profile());Preview p=service.generate("a",new Generate());Generate g=new Generate();g.items=input(p).items;g.items.get(2).locked=true;
  candidates.stream().filter(c->c.id==g.items.get(2).id).findFirst().get().mask=0;
  Preview invalid=service.generate("a",g);assertEquals(1,invalid.invalid.size());assertEquals(g.items.get(2).id,invalid.invalid.get(0).id);
 }
 @Test void failureInSecondPlanItemRollsBackParentAndFirstItem(){
  service.saveProfile("a",profile());Preview p=service.generate("a",new Generate());db.execute("ALTER TABLE volunteer_plan_item ADD CONSTRAINT test_positions CHECK(position_num<=1)");
  assertThrows(Exception.class,()->service.save("a",input(p)));assertTrue(service.plans("a").isEmpty());assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM volunteer_plan_item",Integer.class));
 }
 @Test void failedRechargeLedgerRollsBackBalanceAndApproval(){
  long id=((Number)recharge.submit("a",BigDecimal.ONE,"ALIPAY","rollback_request").get("id")).longValue();db.execute("DROP TABLE wallet_transaction");
  assertThrows(Exception.class,()->recharge.review("admin",id,true));assertEquals(new BigDecimal("100.00"),db.queryForObject("SELECT money FROM user WHERE username='a'",BigDecimal.class));assertEquals("PENDING",db.queryForObject("SELECT status FROM recharge_request WHERE id=?",String.class,id));
 }
}
