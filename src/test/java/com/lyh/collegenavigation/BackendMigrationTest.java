package com.lyh.collegenavigation;
import com.lyh.collegenavigation.common.*;
import com.lyh.collegenavigation.dto.*;
import com.lyh.collegenavigation.entity.*;
import com.fasterxml.jackson.databind.*;
import com.lyh.collegenavigation.service.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.core.io.ClassPathResource;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
 "spring.datasource.url=jdbc:h2:mem:college_test;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=USER",
 "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa", "spring.datasource.password=",
 "backend.cache.enabled=false", "backend.jobs.enabled=false", "backend.rabbit.enabled=false",
 "spring.sql.init.mode=always", "spring.sql.init.schema-locations=classpath:test-schema.sql"
})
class BackendMigrationTest {
 private static final String HASH=new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(4).encode("test");
 @Autowired TestRestTemplate http;
 @Autowired JdbcTemplate jdbc;
 @Autowired SentimentService sentiment;
 @Autowired MajorStatisticsService statistics;
 @BeforeEach void seed() {

  for(String table:Arrays.asList("shop_order_item","shop_order","backend_outbox","shopcar","school_to_province_score","major_range","major","school","province","user_comment","user","goods")) jdbc.update("DELETE FROM `"+table+"`");
  jdbc.update("INSERT INTO province VALUES (1,'河北'),(2,'北京')");
  jdbc.update("INSERT INTO major(id,major_name) VALUES (1,'计算机科学与技术')");
  jdbc.update("INSERT INTO major_range VALUES(1,1,1,1,1,1,1,1,1,1,1,1,1)");
  for(int i=1;i<=25;i++) {
   jdbc.update("INSERT INTO school VALUES(?, ?,985,2,'1.png',?,'公办','综合')",i,"学校"+i,i);
   jdbc.update("INSERT INTO school_to_province_score(school_id,major_id,province_id,data_year,since_minscore,since_minrank,literature_minscore,literature_minrank) VALUES(?,1,1,2022,?,100,0,0)",i,450+i);
   jdbc.update("INSERT INTO user(username,password,identify,status,time) VALUES(?, ?,'管理员','正常',CURRENT_TIMESTAMP)",String.format("user%02d",i),HASH);
   jdbc.update("INSERT INTO goods(id,name,money,src,sold,resource,type,category) VALUES(?,?,10,'book1.png',0,10,'书籍','理学')",i,"商品"+i);
   jdbc.update("INSERT INTO goods(id,name,money,src,sold,resource,type,category) VALUES(?,?,10,'book1.png',0,10,'课程','理学')",i+100,"课程"+i);
   jdbc.update("INSERT INTO user_comment(username,comment,emotion,good,bad,time,major) VALUES('user01',?,1,0,0,'2026-01-01','计算机类')","评论"+i);
  }
 }
 private JsonNode post(String endpoint,Object body) {
  if(!endpoint.startsWith("/admin_")&&!endpoint.equals("/submit_comment"))return http.postForObject(endpoint,body,JsonNode.class);
  org.springframework.http.ResponseEntity<String> login=http.postForEntity("/identify",Collections.singletonMap("username","user01"),String.class);
  Map<String,String> credentials=new HashMap<>();credentials.put("username","user01");credentials.put("password","test");
  login=http.postForEntity("/identify",credentials,String.class);
  org.springframework.http.HttpHeaders headers=new org.springframework.http.HttpHeaders();headers.add("Cookie",login.getHeaders().getFirst("Set-Cookie"));
  return http.postForObject(endpoint,new org.springframework.http.HttpEntity<>(body,headers),JsonNode.class);
 }
 private Map<String,Object> volunteer(int page,String sort,String major) {
  Map<String,Object> q=new HashMap<>(); q.put("score_province","河北");q.put("major",major);q.put("school_province","全部");q.put("school_level","全部");q.put("score",600);q.put("pageNum",page);q.put("pageSize",10);q.put("sort",sort);return q;
 }
 @Test void volunteerSqlPagesAndSortsAcrossAllRows() {
  JsonNode a=post("/start_select",volunteer(1,"scoreAsc","物理化学生物")).get("data");
  JsonNode b=post("/start_select",volunteer(2,"scoreAsc","物化生")).get("data");
  assertEquals(25,a.get("total").asInt());assertEquals(3,a.get("pages").asInt());assertEquals(10,a.get("records").size());
  assertEquals(451,a.get("records").get(0).get("since_minscore").asInt());
  assertEquals(461,b.get("records").get(0).get("since_minscore").asInt());
  assertEquals(475,post("/start_select",volunteer(1,"scoreDesc","物化生")).get("data").get("records").get(0).get("since_minscore").asInt());
  JsonNode last=post("/start_select",volunteer(999,"default","物化生")).get("data");assertEquals(3,last.get("pageNum").asInt());assertEquals(5,last.get("records").size());
 }
 @Test void subjectWhitelistAndBoundFiltersRejectInjection() {
  assertEquals(400,http.postForEntity("/start_select",volunteer(1,"default","option1 OR 1=1"),String.class).getStatusCodeValue());
  Map<String,Object> q=volunteer(1,"default","物化生");q.put("school_province","北京' OR '1'='1");assertEquals(0,post("/start_select",q).get("data").get("total").asInt());
  for(String subjects:Arrays.asList("物化生","物化政","物化地","物生政","物生地","物地政","历化地","历化生","历化政","历生政","历生地","历地政")) assertTrue(VolunteerService.subjectOption(subjects)>0);
 }
 @Test void historyUsesLiteratureScoreForBothFilterAndSort() {
  jdbc.update("UPDATE school_to_province_score SET literature_minscore=since_minscore,since_minscore=0");
  JsonNode page=post("/start_select",volunteer(2,"scoreDesc","历政地")).get("data");assertEquals(25,page.get("total").asInt());assertEquals(465,page.get("records").get(0).get("literature_minscore").asInt());
 }
 @Test void adminAndResourcesAndCommentsHaveIndependentPages() {
  Map<String,Object> q=new HashMap<>();q.put("pageNum",2);q.put("pageSize",10);
  for(String endpoint:Arrays.asList("/admin_getusers","/admin_getcomments","/admin_getgoods")) {
   JsonNode page=post(endpoint,q);assertEquals(endpoint.equals("/admin_getgoods")?50:25,page.get("total").asInt());assertEquals(2,page.get("pageNum").asInt());assertEquals(10,page.get("records").size());
  }
  q.put("flag",0);q.put("name","计算机类");
  for(String endpoint:Arrays.asList("/get_bookdata","/get_classdata","/get_comment")) {
   JsonNode page=post(endpoint,q).get("data");assertEquals(25,page.get("total").asInt());assertEquals(2,page.get("pageNum").asInt());assertEquals(10,page.get("records").size());
  }
  q.put("findusername","no-such-user");assertEquals(0,post("/admin_getusers",q).get("total").asInt());
 }
 @Test void pageBoundsAreLimited() {
  PageRequest q=new PageRequest();q.setPageNum(-1);q.setPageSize(50000);assertEquals(1,q.getPageNum());assertEquals(100,q.getPageSize());q.setPageSize(0);assertEquals(1,q.getPageSize());
 }
 @Test void nativeStatisticsMatchHistoricalOutputs() throws Exception {
  ObjectMapper json=new ObjectMapper();
  try(java.io.BufferedReader reader=new java.io.BufferedReader(new java.io.InputStreamReader(new ClassPathResource("static/data/major_output/part-r-00000").getInputStream(),java.nio.charset.StandardCharsets.UTF_8))) {
   String line;while((line=reader.readLine())!=null) {
    JsonNode old=json.readTree(line);com.alibaba.fastjson.JSONArray values=statistics.abilities(old.get("subject").asText()).getJSONObject(0).getJSONArray("value");
    for(int i=0;i<15;i++) assertEquals(old.get("value").get(i).asDouble(),values.getDoubleValue(i),0.011);
   }
  }
  try(java.io.BufferedReader reader=new java.io.BufferedReader(new java.io.InputStreamReader(new ClassPathResource("static/data/Hot_job_salary_output/part-r-00000").getInputStream(),java.nio.charset.StandardCharsets.UTF_8))) {
   String line;while((line=reader.readLine())!=null) {
    JsonNode old=json.readTree(line);boolean found=false;
    for(Object row:statistics.salaries(old.get("subject").asText())) {
     com.alibaba.fastjson.JSONObject current=(com.alibaba.fastjson.JSONObject)row;
     if(current.getString("job").equals(old.get("job").asText())) {assertEquals(old.get("salary").asDouble(),current.getDoubleValue("salary"),0.011);found=true;}
    }assertTrue(found);
   }
  }
  assertEquals(0,statistics.salaries("不存在").size());
  assertEquals(statistics.abilities("计算机类").toJSONString(),statistics.abilities("计算机").toJSONString());
  assertEquals(statistics.salaries("计算机类").toJSONString(),statistics.salaries("计算机").toJSONString());
 }
 @Test void commentsClassifyInsideJvmWithoutTouchingTrainingFiles() {
  Map<String,Object> q=new HashMap<>();q.put("username","user01");q.put("identify","学生");q.put("comment","这个专业非常好，就业前景优秀");q.put("major","计算机类");q.put("src","icon (1)");
  assertEquals(1,post("/submit_comment",q).asInt());
  assertEquals(sentiment.predict(q.get("comment").toString()),jdbc.queryForObject("SELECT emotion FROM user_comment WHERE comment=?",Integer.class,q.get("comment")));
  assertEquals(1,post("/init_emotionmodel",null).asInt());
  q.put("comment","");assertEquals(0,post("/submit_comment",q).get("code").asInt());
 }

}
