package com.lyh.collegenavigation;
import com.fasterxml.jackson.databind.JsonNode;
import com.lyh.collegenavigation.service.NewGaokaoPolicy;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
 "spring.datasource.url=jdbc:h2:mem:volunteer312;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=USER",
 "spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=",
 "backend.cache.enabled=false","backend.jobs.enabled=false","backend.rabbit.enabled=false",
 "spring.sql.init.mode=always","spring.sql.init.schema-locations=classpath:test-schema.sql"
})
class Volunteer312Test {
 @Autowired JdbcTemplate db;@Autowired TestRestTemplate http;@Autowired NewGaokaoPolicy policy;
 static final String[][] SUBJECTS={{"物理","化学","生物"},{"物理","化学","政治"},{"物理","化学","地理"},{"物理","生物","政治"},{"物理","生物","地理"},{"物理","地理","政治"},{"历史","化学","地理"},{"历史","化学","生物"},{"历史","化学","政治"},{"历史","生物","政治"},{"历史","生物","地理"},{"历史","地理","政治"}};
 @BeforeEach void seed(){
  for(String table:Arrays.asList("gaokao_admission","school_major","gaokao_school_profile","school_to_province_score","major_range","major","school","province"))db.update("DELETE FROM "+table);
  db.update("INSERT INTO province VALUES(1,'河北'),(2,'贵州'),(3,'河南'),(4,'北京'),(5,'西藏')");
  db.update("INSERT INTO school VALUES(1,'学校一',985,4,'1.png',1,'公办','综合')");
  for(int option=1;option<=12;option++){
   db.update("INSERT INTO major(id,major_name) VALUES(?,?)",option,"专业"+option);
   Object[] flags=new Object[13];flags[0]=option;for(int i=1;i<=12;i++)flags[i]=i==option?1:0;
   db.update("INSERT INTO major_range VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",flags);
   add(option,1,2022,option<=6?400+option:0,option>6?400+option:0);
  }
  add(1,1,2020,50,0);add(7,1,2020,0,60);
  add(1,2,2023,70,0);add(7,2,2023,0,80);
  add(1,3,2024,90,0);add(7,3,2024,0,100);
 }
 void add(int major,int province,int year,int physics,int history){db.update("INSERT INTO school_to_province_score(school_id,major_id,province_id,data_year,since_minscore,since_minrank,literature_minscore,literature_minrank) VALUES(1,?,?,?,?,?,?,?)",major,province,year,physics,physics>0?1000:0,history,history>0?2000:0);}
 Map<String,Object> query(int option){Map<String,Object> q=new HashMap<>();q.put("score_province","河北");q.put("examMode","3+1+2");q.put("firstSubject",SUBJECTS[option-1][0]);q.put("secondarySubjects",Arrays.asList(SUBJECTS[option-1][1],SUBJECTS[option-1][2]));q.put("score",600);q.put("school_province","全部");q.put("school_level","全部");q.put("pageNum",1);q.put("pageSize",10);q.put("sort","scoreAsc");return q;}
 JsonNode search(Map<String,Object> query){org.springframework.http.ResponseEntity<JsonNode> r=http.postForEntity("/start_select",query,JsonNode.class);assertEquals(200,r.getStatusCodeValue());return r.getBody().path("data");}
 void bad(Map<String,Object> q){assertEquals(400,http.postForEntity("/start_select",q,String.class).getStatusCodeValue());}
 @Test void allTwelveCombinationsUseExactlyTheirExistingOptionColumn(){for(int option=1;option<=12;option++){JsonNode page=search(query(option));assertEquals(1,page.path("total").asInt());JsonNode row=page.path("records").get(0);assertEquals(option,row.path("major_id").asInt());assertEquals(option<=6?"PHYSICS":"HISTORY",row.path("admission_track").asText());assertEquals(400+option,row.path("min_score").asInt());assertEquals(2022,row.path("data_year").asInt());}}
 @Test void firstReformYearIsInclusiveAndEarlierScienceHumanitiesRowsNeverLeak(){add(1,1,2021,500,0);add(7,1,2021,0,510);for(int option:new int[]{1,7}){JsonNode page=search(query(option));assertEquals(2,page.path("total").asInt());for(JsonNode row:page.path("records"))assertTrue(row.path("data_year").asInt()>=2021);}}
 @Test void fourthAndFifthBatchUse2024And2025Boundaries(){
  for(int option:new int[]{1,7}){Map<String,Object> q=query(option);q.put("score_province","贵州");assertEquals(0,search(q).path("total").asInt());add(option,2,2024,option==1?550:0,option==7?540:0);JsonNode page=search(q);assertEquals(1,page.path("total").asInt());assertEquals(2024,page.path("records").get(0).path("data_year").asInt());q.put("score_province","河南");assertEquals(0,search(q).path("total").asInt());add(option,3,2025,option==1?560:0,option==7?530:0);assertEquals(2025,search(q).path("records").get(0).path("data_year").asInt());}
 }
 @Test void unsupportedAndUnknownProvincesAreRejected(){for(String province:Arrays.asList("北京","天津","上海","浙江","山东","海南","西藏","新疆","不存在")){Map<String,Object> q=query(1);q.put("score_province",province);bad(q);}}
 @Test void incompleteDuplicateForeignAndTraditionalSubjectsAreRejected(){
  for(String first:Arrays.asList("文科","理科","化学","")){Map<String,Object> q=query(1);q.put("firstSubject",first);bad(q);}
  for(List<String> secondary:Arrays.asList(Collections.<String>emptyList(),Collections.singletonList("化学"),Arrays.asList("化学","化学"),Arrays.asList("化学","历史"),Arrays.asList("化学","生物","政治"))){Map<String,Object> q=query(1);q.put("secondarySubjects",secondary);bad(q);}
  Map<String,Object> q=query(1);q.remove("secondarySubjects");bad(q);q=query(1);q.remove("firstSubject");bad(q);
  for(String mode:Arrays.asList("文理分科","3+3","理科")){q=query(1);q.put("examMode",mode);bad(q);}
 }
 @Test void legacyFullCombinationIsCompatibleButOldArtsScienceAndConflictingFieldsAreRejected(){
  for(String invalid:Arrays.asList("文科","理科","物历化","化生政","物化化","option1 OR 1=1")){Map<String,Object> q=query(1);q.remove("firstSubject");q.remove("secondarySubjects");q.put("major",invalid);bad(q);}
  Map<String,Object> q=query(1);q.remove("firstSubject");q.remove("secondarySubjects");q.put("major","生物+物理+化学");assertEquals(1,search(q).path("total").asInt());
  q=query(1);q.put("major","历政地");bad(q);q=query(1);q.put("firstExamYear",1900);assertEquals(1,search(q).path("total").asInt());
 }
 @Test void invalidAndUnclassifiedGeneratedTracksAreNotReturned(){add(1,1,2022,500,500);add(7,1,2022,500,500);add(1,1,2022,-1,0);add(7,1,2022,0,0);assertEquals(1,search(query(1)).path("total").asInt());assertEquals(1,search(query(7)).path("total").asInt());}
 @Test void databasePagingScoreSortAndOtherFiltersRemainEffective(){add(1,1,2021,430,0);add(1,1,2023,420,0);Map<String,Object> q=query(1);q.put("pageSize",1);q.put("pageNum",2);assertEquals(420,search(q).path("records").get(0).path("min_score").asInt());q.put("sort","scoreDesc");q.put("pageNum",1);assertEquals(430,search(q).path("records").get(0).path("min_score").asInt());q.put("school_province","贵州");assertEquals(0,search(q).path("total").asInt());q.put("school_province","北京");q.put("school_level","2");assertEquals(0,search(q).path("total").asInt());}
 @Test void defaultPrioritizesSchoolTierAcrossDataSourcesAndPages() {
  db.update("INSERT INTO school VALUES(2,'专科学校',3,4,'2.png',0,'公办','综合'),"
      + "(3,'普通本科',2,4,'3.png',0,'公办','综合'),(4,'双一流学校',11,4,'4.png',0,'公办','综合'),"
      + "(5,'新记录211学校',0,4,'5.png',0,'公办','综合')");
  db.update("INSERT INTO school_to_province_score(school_id,major_id,province_id,data_year,since_minscore,since_minrank,literature_minscore,literature_minrank)"
      + " VALUES(2,1,1,2022,350,1000,0,0),(3,1,1,2022,510,1000,0,0),(4,1,1,2022,450,1000,0,0)");
  db.update("INSERT INTO gaokao_school_profile(school_id,education_level,ownership,is_985,is_211,is_double_first_class) VALUES(5,'本科','公办',false,true,true)");
  db.update("INSERT INTO school_major(id,school_id,major_id,admission_name) VALUES(1,5,1,'专业一')");
  db.update("INSERT INTO gaokao_admission(id,school_major_id,school_id,major_id,province_id,data_year,admission_track,min_score,subject_mask)"
      + " VALUES(1,1,5,1,1,2025,'PHYSICS',430,1),(2,1,5,1,1,2026,'PHYSICS',445,1)");

  Map<String,Object> q = query(1);
  q.remove("sort");
  q.put("pageSize", 3);
  JsonNode firstPage = search(q);
  assertEquals(6, firstPage.path("total").asInt());
  assertIterableEquals(Arrays.asList(1,5,5), schoolIds(firstPage));
  assertEquals(445, firstPage.path("records").get(1).path("min_score").asInt());
  q.put("sort", "default");
  q.put("pageNum", 2);
  assertIterableEquals(Arrays.asList(4,3,2), schoolIds(search(q)));

  q.put("pageNum", 1);
  q.put("sort", "scoreAsc");
  assertIterableEquals(Arrays.asList(2,1,5), schoolIds(search(q)));
  q.put("sort", "scoreDesc");
  assertIterableEquals(Arrays.asList(3,4,5), schoolIds(search(q)));
 }

 private List<Integer> schoolIds(JsonNode page) {
  List<Integer> result = new ArrayList<>();
  for (JsonNode row : page.path("records")) result.add(row.path("school_id").asInt());
  return result;
 }
 @Test void queriesPreserveAllHistoricalRecordsAndSharedPolicyIsPublic(){int before=db.queryForObject("SELECT COUNT(*) FROM school_to_province_score",Integer.class);search(query(1));search(query(7));assertEquals(before,db.queryForObject("SELECT COUNT(*) FROM school_to_province_score",Integer.class));assertEquals(2,db.queryForObject("SELECT COUNT(*) FROM school_to_province_score WHERE province_id=1 AND data_year=2020",Integer.class));JsonNode metadata=http.getForObject("/data/volunteer-312-policy.json",JsonNode.class);assertEquals(23,metadata.path("firstExamYears").size());assertEquals(2021,policy.firstExamYear("河北"));assertEquals(2024,policy.firstExamYear("贵州"));assertEquals(2025,policy.firstExamYear("河南"));assertEquals(policy.version(),metadata.path("version").asText());}
 @Test void currentAdmissionsUseRecordRulesAndYearRatherThanGlobalMajorMatrix(){
  db.update("INSERT INTO gaokao_school_profile(school_id,education_level,ownership,is_985,is_211,is_double_first_class) VALUES(1,'本科','公办',true,true,true)");
  db.update("INSERT INTO school_major(id,school_id,major_id,admission_name,notes) VALUES(1,1,1,'计算机类(实验班)','测试样本，不导入主库')");
  db.update("INSERT INTO gaokao_admission(id,school_major_id,school_id,major_id,province_id,data_year,admission_track,batch,major_group,min_score,min_rank,subject_requirement,subject_mask,source_url) VALUES(1,1,1,1,1,2025,'PHYSICS','本科批','101',500,NULL,'首选物理，再选化学',7,'https://example.org/test-fixture')");
  db.update("INSERT INTO gaokao_admission(id,school_major_id,school_id,major_id,province_id,data_year,admission_track,batch,major_group,min_score,subject_requirement,subject_mask) VALUES(2,1,1,1,1,2026,'PHYSICS','本科批','102',520,'首选物理，再选化学、生物(2科必选)',1)");
  Map<String,Object> q=query(2);q.put("dataYear",2025);JsonNode page=search(q);assertEquals(1,page.path("total").asInt());JsonNode row=page.path("records").get(0);assertEquals(1000000001L,row.path("admission_id").asLong());assertEquals("计算机类(实验班)",row.path("major_name").asText());assertTrue(row.path("min_rank").isMissingNode()||row.path("min_rank").isNull());assertTrue(row.path("is_211").asBoolean());
  q=query(5);q.put("dataYear",2025);assertEquals(0,search(q).path("total").asInt());
  q=query(2);q.put("dataYear",2026);assertEquals(0,search(q).path("total").asInt());q=query(1);q.put("dataYear",2026);assertEquals(520,search(q).path("records").get(0).path("min_score").asInt());
  q.put("school_level","211");assertEquals(1,search(q).path("total").asInt());q.put("school_level","11");assertEquals(1,search(q).path("total").asInt());q.put("school_level","民办本科");assertEquals(0,search(q).path("total").asInt());
  q=query(1);q.put("dataYear",2027);bad(q);q.put("dataYear",2020);bad(q);
 }
 @Test void culturalScoresUseSevenHundredFiftyPointScale() {
  for(int score : new int[]{0,180,300,750}) {
   Map<String,Object> q = query(1);
   q.put("score",score);
   search(q);
  }
  for(int score : new int[]{-1,751,900}) {
   Map<String,Object> q = query(1);
   q.put("score",score);
   bad(q);
  }
 }

}
