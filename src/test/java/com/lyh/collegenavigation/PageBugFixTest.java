package com.lyh.collegenavigation;

import com.fasterxml.jackson.databind.*;
import com.lyh.collegenavigation.security.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.web.server.LocalServerPort;
import org.springframework.context.annotation.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import javax.servlet.http.*;
import javax.websocket.*;
import java.net.URI;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
 "spring.datasource.url=jdbc:h2:mem:page_bug_test;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=USER",
 "spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=",
 "backend.cache.enabled=false","backend.jobs.enabled=false","backend.rabbit.enabled=false",
 "backend.ai.api-key=","backend.ai.api-key-file=not-a-real-key-file",
 "spring.sql.init.mode=always","spring.sql.init.schema-locations=classpath:test-schema.sql"
})
@Import(PageBugFixTest.ExpiryConfig.class)
class PageBugFixTest {
 @Autowired TestRestTemplate http;@Autowired JdbcTemplate db;@Autowired Passwords passwords;@Autowired JwtTokens tokens;@Autowired ObjectMapper json;@LocalServerPort int port;
 @BeforeEach void seed(){
  db.update("DELETE FROM user_comment");db.update("DELETE FROM user");
  String hash=passwords.encode("Secret123");
  for(String name:Arrays.asList("alice","bob","manager"))db.update("INSERT INTO user(username,password,identify,status,sex,phone,email,src,money,chance) VALUES(?, ?,?,'正常','男','13000000000','test@example.com','icon (1)',37,5)",name,hash,name.equals("manager")?"管理员":"学生");
 }
 ResponseEntity<JsonNode> call(String path,HttpMethod method,Object body,String cookie,String token){HttpHeaders h=new HttpHeaders();h.setContentType(MediaType.APPLICATION_JSON);if(cookie!=null)h.add("Cookie",cookie);if(token!=null)h.setBearerAuth(token);return http.exchange(path,method,new HttpEntity<>(body,h),JsonNode.class);}
 String login(String name){Map<String,String> body=new HashMap<>();body.put("username",name);body.put("password","Secret123");ResponseEntity<JsonNode> result=call("/identify",HttpMethod.POST,body,null,null);assertEquals(1,result.getBody().path("code").asInt());return result.getHeaders().getFirst("Set-Cookie").split(";",2)[0];}
 class Socket implements AutoCloseable {
  final BlockingQueue<String> frames=new LinkedBlockingQueue<>();final CountDownLatch closed=new CountDownLatch(1);final Session session;
  Socket(String path,String cookie)throws Exception {
   ClientEndpointConfig config=ClientEndpointConfig.Builder.create().configurator(new ClientEndpointConfig.Configurator(){@Override public void beforeRequest(Map<String,List<String>> h){h.put("Cookie",Collections.singletonList(cookie));}}).build();
   session=ContainerProvider.getWebSocketContainer().connectToServer(new Endpoint(){@Override public void onOpen(Session s,EndpointConfig c){s.addMessageHandler(new MessageHandler.Whole<String>(){public void onMessage(String text){frames.add(text);}});}@Override public void onClose(Session s,CloseReason r){closed.countDown();}},config,new URI("ws://localhost:"+port+path));
  }
  JsonNode matching(java.util.function.Predicate<JsonNode> condition)throws Exception {long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(4);while(System.nanoTime()<end){String frame=frames.poll(100,TimeUnit.MILLISECONDS);if(frame!=null){JsonNode value=json.readTree(frame);if(condition.test(value))return value;}}fail("Expected WebSocket frame not received");return null;}
  void send(String target,String content)throws Exception {Map<String,String> m=new HashMap<>();m.put("fromname","forged");m.put("username","manager");m.put("toname",target);m.put("content",content);session.getBasicRemote().sendText(json.writeValueAsString(m));}
  public void close()throws Exception{if(session.isOpen())session.close();}
 }
 @Test void trustedSenderMinimalBroadcastAndNormalBidirectionalMessages()throws Exception {
  try(Socket a=new Socket("/chat",login("alice"));Socket b=new Socket("/chat",login("bob"))){
   JsonNode online=b.matching(n->"system".equals(n.path("fromname").asText())&&n.path("content").size()==2);
   for(JsonNode user:online.path("content")){Set<String> fields=new HashSet<>();user.fieldNames().forEachRemaining(fields::add);assertEquals(new HashSet<>(Arrays.asList("username","src","identify")),fields);}
   a.send("bob","hello");JsonNode received=b.matching(n->"hello".equals(n.path("content").asText()));assertEquals("alice",received.path("fromname").asText());
   b.send("alice","reply");assertEquals("bob",a.matching(n->"reply".equals(n.path("content").asText())).path("fromname").asText());
  }
 }
 @Test void oldConnectionCloseAndLogoutDoNotRevokeAnotherLoginSession()throws Exception {
  String first=login("alice"),second=login("alice");
  try(Socket old=new Socket("/chat",first);Socket newer=new Socket("/chat",first);Socket otherLogin=new Socket("/chat",second);Socket b=new Socket("/chat",login("bob"));Socket ai=new Socket("/AI_chat",first);Socket otherAi=new Socket("/AI_chat",second)){
   ai.matching(n->"ready".equals(n.path("type").asText()));otherAi.matching(n->"ready".equals(n.path("type").asText()));old.close();assertTrue(old.closed.await(3,TimeUnit.SECONDS));
   b.send("alice","after-old-close");newer.matching(n->"after-old-close".equals(n.path("content").asText()));otherLogin.matching(n->"after-old-close".equals(n.path("content").asText()));
   assertEquals(1,call("/logout",HttpMethod.POST,new HashMap<>(),first,null).getBody().path("code").asInt());
   assertTrue(newer.closed.await(3,TimeUnit.SECONDS));assertTrue(ai.closed.await(3,TimeUnit.SECONDS));
   assertTrue(otherLogin.session.isOpen());assertTrue(otherAi.session.isOpen());otherLogin.send("bob","still-valid");b.matching(n->"still-valid".equals(n.path("content").asText()));
   assertThrows(Exception.class,()->newer.send("bob","must-not-forward"));
  }
 }
 @Test void sessionDestructionClosesChatAndAiWithoutLogoutController()throws Exception {
  String cookie=login("alice");try(Socket chat=new Socket("/chat",cookie);Socket ai=new Socket("/AI_chat",cookie)){
   ai.matching(n->"ready".equals(n.path("type").asText()));assertEquals(200,call("/test/expire-session",HttpMethod.POST,new HashMap<>(),cookie,null).getStatusCodeValue());
   assertTrue(chat.closed.await(3,TimeUnit.SECONDS));assertTrue(ai.closed.await(3,TimeUnit.SECONDS));
  }
 }
 @Test void profilePersistsOwnWhitelistedFieldsAndRejectsPrivilegeOrOwnerInjection(){
  Map<String,Object> draft=new HashMap<>();draft.put("sex","女");draft.put("phone","13000000001");draft.put("email","alice@example.com");draft.put("src","icon (2)");
  String token=tokens.issue("alice");ResponseEntity<JsonNode> response=call("/api/profile",HttpMethod.PUT,draft,null,token);assertEquals(200,response.getStatusCodeValue());assertEquals("女",response.getBody().path("data").path("sex").asText());assertFalse(response.getBody().path("data").has("password"));
  assertEquals("13000000001",db.queryForObject("SELECT phone FROM user WHERE username='alice'",String.class));
  for(String field:Arrays.asList("username","identify","password","v","money","chance","status")){Map<String,Object> bad=new HashMap<>(draft);bad.put(field,field.equals("username")?"bob":"管理员");assertEquals(400,call("/api/profile",HttpMethod.PUT,bad,null,token).getStatusCodeValue(),field);}
  assertEquals("13000000000",db.queryForObject("SELECT phone FROM user WHERE username='bob'",String.class));assertEquals("学生",db.queryForObject("SELECT identify FROM user WHERE username='alice'",String.class));assertEquals(37,db.queryForObject("SELECT money FROM user WHERE username='alice'",Integer.class));
  draft.put("email","invalid");assertEquals(400,call("/api/profile",HttpMethod.PUT,draft,null,token).getStatusCodeValue());assertEquals("alice@example.com",db.queryForObject("SELECT email FROM user WHERE username='alice'",String.class));assertEquals(401,call("/api/profile",HttpMethod.PUT,draft,null,null).getStatusCodeValue());
 }
 @Test void identicalCommentsDeleteByUniqueIdAndExplicitBatchOnly(){
  for(int i=1;i<=4;i++)db.update("INSERT INTO user_comment(id,username,comment) VALUES(?,'alice','identical')",i);
  String admin=tokens.issue("manager");assertEquals(1,call("/admin_deletecomment",HttpMethod.POST,Collections.singletonMap("id",1),null,admin).getBody().asInt());assertEquals(3,db.queryForObject("SELECT COUNT(*) FROM user_comment",Integer.class));
  assertEquals(2,call("/admin_manydeletecomment",HttpMethod.POST,Collections.singletonMap("ids",Arrays.asList(2,3,3)),null,admin).getBody().asInt());assertEquals(4,db.queryForObject("SELECT id FROM user_comment",Integer.class));
  assertEquals(400,call("/admin_deletecomment",HttpMethod.POST,Collections.singletonMap("comment","identical"),null,admin).getStatusCodeValue());assertEquals(400,call("/admin_manydeletecomment",HttpMethod.POST,Collections.singletonMap("ids",Collections.emptyList()),null,admin).getStatusCodeValue());assertEquals(403,call("/admin_deletecomment",HttpMethod.POST,Collections.singletonMap("id",4),null,tokens.issue("alice")).getStatusCodeValue());
 }
 @Test void deletedStatusFilterMatchesBothHistoricalAndCanonicalValues(){
  String admin=tokens.issue("manager");call("/admin_deleteuser",HttpMethod.POST,Collections.singletonMap("username","alice"),null,admin);db.update("UPDATE user SET status='注销' WHERE username='bob'");
  for(String status:Arrays.asList("注销","已注销"))assertEquals(2,call("/admin_getusers",HttpMethod.POST,Collections.singletonMap("status",status),null,admin).getBody().path("total").asInt());
 }
 @TestConfiguration static class ExpiryConfig {@Bean ExpiryEndpoint expiryEndpoint(){return new ExpiryEndpoint();}}
 @RestController static class ExpiryEndpoint {@PostMapping("/test/expire-session") public Map<String,Boolean> expire(HttpServletRequest request){request.getSession(false).invalidate();return Collections.singletonMap("expired",true);}}
}
