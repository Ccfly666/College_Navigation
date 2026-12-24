package com.lyh.collegenavigation;
import com.fasterxml.jackson.databind.*;
import com.lyh.collegenavigation.ai.*;
import com.lyh.collegenavigation.config.*;
import com.lyh.collegenavigation.controller.*;
import com.sun.net.httpserver.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.web.server.LocalServerPort;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import javax.websocket.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
 "spring.datasource.url=jdbc:h2:mem:cloud_ai_test;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=USER",
 "spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=",
 "backend.cache.enabled=false","backend.jobs.enabled=false","backend.rabbit.enabled=false",
 "backend.ai.api-key=fixture-key-only-never-a-real-key","backend.ai.api-key-file=nonexistent-test-key-file",
 "backend.ai.disable-thinking=true","backend.ai.rate-limit=1000","backend.ai.core-threads=1","backend.ai.max-threads=1","backend.ai.queue-capacity=1","backend.ai.history-turns=2","backend.ai.read-timeout-ms=1000",
 "spring.sql.init.mode=always","spring.sql.init.schema-locations=classpath:test-schema.sql"
})
class AiCloudIntegrationTest {
 static final ObjectMapper JSON=new ObjectMapper();static final BlockingQueue<JsonNode> REQUESTS=new LinkedBlockingQueue<>();
 static final AtomicInteger STATUS=new AtomicInteger(200),DELAY=new AtomicInteger(0);static final AtomicBoolean INVALID=new AtomicBoolean(false),AUTH_VALID=new AtomicBoolean(false);
 static final AtomicBoolean HOLD=new AtomicBoolean();static CountDownLatch RELEASE=new CountDownLatch(1),DISCONNECTED=new CountDownLatch(1);
 static final ExecutorService EXECUTOR=Executors.newCachedThreadPool();static final HttpServer UPSTREAM=start();
 static HttpServer start(){try{
  HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);server.setExecutor(EXECUTOR);
  server.createContext("/chat/completions",exchange->{
   try{
    AUTH_VALID.set("Bearer fixture-key-only-never-a-real-key".equals(exchange.getRequestHeaders().getFirst("Authorization")));
    JsonNode request=JSON.readTree(exchange.getRequestBody());REQUESTS.add(request);int status=STATUS.get(),delay=DELAY.get();boolean invalid=INVALID.get();
    if(delay>0)try{Thread.sleep(delay);}catch(InterruptedException e){Thread.currentThread().interrupt();}
    if(status!=200||invalid){String body=status!=200?"{\"error\":{\"message\":\"private-upstream-details\"}}":"{}";byte[] bytes=body.getBytes(StandardCharsets.UTF_8);exchange.getResponseHeaders().set("Content-Type","application/json");exchange.sendResponseHeaders(status,bytes.length);exchange.getResponseBody().write(bytes);return;}
    exchange.getResponseHeaders().set("Content-Type","text/event-stream;charset=UTF-8");exchange.sendResponseHeaders(200,0);
    OutputStream output=exchange.getResponseBody();write(output,"data: {\"choices\":[{\"delta\":{\"role\":\"assistant\"}}]}\n\n");
    write(output,"data: "+delta("回答:")+"\n\n");
    if(HOLD.get())try{while(!RELEASE.await(50,TimeUnit.MILLISECONDS))write(output,": heartbeat\n\n");}catch(InterruptedException e){Thread.currentThread().interrupt();return;}catch(IOException e){DISCONNECTED.countDown();return;}
    String question=request.path("messages").get(request.path("messages").size()-1).path("content").asText();
    if("partial-failure".equals(question))return;
    write(output,"data: "+delta(question)+"\n\n");
    write(output,"data: {\"choices\":[{\"delta\":{},\"finish_reason\":\"stop\"}]}\n\ndata: [DONE]\n\n");
   }finally{exchange.close();}
  });server.start();return server;
 }catch(IOException e){throw new ExceptionInInitializerError(e);}}
 static String delta(String text)throws IOException{return JSON.writeValueAsString(Collections.singletonMap("choices",Collections.singletonList(Collections.singletonMap("delta",Collections.singletonMap("content",text)))));}
 static void write(OutputStream output,String data)throws IOException{output.write(data.getBytes(StandardCharsets.UTF_8));output.flush();}
 @DynamicPropertySource static void endpoint(DynamicPropertyRegistry registry){registry.add("backend.ai.endpoint",()->"http://127.0.0.1:"+UPSTREAM.getAddress().getPort()+"/chat/completions");}
 @AfterAll static void stop(){UPSTREAM.stop(0);EXECUTOR.shutdownNow();}
 @Autowired CloudAiClient cloud;@Autowired TestRestTemplate http;@Autowired JdbcTemplate db;@Autowired AiSettings settings;@LocalServerPort int port;
 @BeforeEach void seed(){REQUESTS.clear();HOLD.set(false);RELEASE=new CountDownLatch(1);DISCONNECTED=new CountDownLatch(1);STATUS.set(200);DELAY.set(0);INVALID.set(false);String hash=new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(4).encode("Secret123");db.update("DELETE FROM user");db.update("INSERT INTO user(username,password,identify,status) VALUES('alice',?,'学生','正常'),('bob',?,'学生','正常'),('carol',?,'学生','正常')",hash,hash,hash);}
 String login(String username){ResponseEntity<JsonNode> result=http.postForEntity("/identify",new HashMap<String,String>(){{put("username",username);put("password","Secret123");}},JsonNode.class);assertEquals(1,result.getBody().path("code").asInt());return result.getHeaders().getFirst("Set-Cookie").split(";",2)[0];}
 class Socket implements AutoCloseable {
  final BlockingQueue<String> received=new LinkedBlockingQueue<>();final CountDownLatch closed=new CountDownLatch(1);final Session session;
  Socket(String cookie)throws Exception{
   ClientEndpointConfig config=ClientEndpointConfig.Builder.create().configurator(new ClientEndpointConfig.Configurator(){@Override public void beforeRequest(Map<String,List<String>> headers){if(cookie!=null)headers.put("Cookie",Collections.singletonList(cookie));}}).build();
   session=ContainerProvider.getWebSocketContainer().connectToServer(new Endpoint(){@Override public void onOpen(Session session,EndpointConfig config){session.addMessageHandler(new MessageHandler.Whole<String>(){@Override public void onMessage(String text){received.add(text);}});}@Override public void onClose(Session session,CloseReason reason){closed.countDown();}},config,new URI("ws://localhost:"+port+"/AI_chat"));
  }
  JsonNode receive()throws Exception{String text=received.poll(8,TimeUnit.SECONDS);assertNotNull(text,"Expected AI WebSocket frame");return JSON.readTree(text);}
  void send(String question,String id)throws Exception{Map<String,String> message=new HashMap<>();message.put("content",question);message.put("requestId",id);session.getBasicRemote().sendText(JSON.writeValueAsString(message));}
  JsonNode finish(String id)throws Exception{StringBuilder answer=new StringBuilder();for(int i=0;i<100;i++){JsonNode event=receive();if(!id.equals(event.path("requestId").asText()))continue;if("delta".equals(event.path("type").asText()))answer.append(event.path("content").asText());if("error".equals(event.path("type").asText()))return event;if("done".equals(event.path("type").asText())){((com.fasterxml.jackson.databind.node.ObjectNode)event).put("content",answer.toString());return event;}}throw new AssertionError("No terminal frame");}
  JsonNode ask(String question)throws Exception{String id=UUID.randomUUID().toString();send(question,id);return finish(id);}
  @Override public void close()throws Exception{session.close();}
 }
 @Test void actualWebSocketRoundTripKeepsBoundedIsolatedHistory()throws Exception{
  try(Socket alice=new Socket(login("alice"));Socket bob=new Socket(login("bob"))){
   assertTrue(alice.receive().path("configured").asBoolean());assertEquals("ready",bob.receive().path("type").asText());
   for(int i=0;i<4;i++){JsonNode answer=alice.ask("AliceQ"+i);assertEquals("done",answer.path("type").asText());assertEquals("回答:AliceQ"+i,answer.path("content").asText());JsonNode request=REQUESTS.poll(2,TimeUnit.SECONDS);assertEquals(Math.min(2+i*2,6),request.path("messages").size());assertEquals("disabled",request.path("thinking").path("type").asText());assertTrue(request.path("stream").asBoolean());if(i==3)assertFalse(request.toString().contains("AliceQ0"));}
   bob.session.getBasicRemote().sendText("{\"username\":\"alice\",\"requestId\":\"bob_request\",\"content\":\"BobQ\"}");assertEquals("回答:BobQ",bob.finish("bob_request").path("content").asText());JsonNode request=REQUESTS.poll(2,TimeUnit.SECONDS);assertEquals(2,request.path("messages").size());assertFalse(request.toString().contains("AliceQ"));assertTrue(AUTH_VALID.get());
  }
 }
 @Test void upstreamErrorsAreSafeAndConnectionCanRetry()throws Exception{
  try(Socket socket=new Socket(login("alice"))){socket.receive();
   for(int status:new int[]{401,429,500}){STATUS.set(status);JsonNode error=socket.ask("失败请求");assertEquals("error",error.path("type").asText());assertFalse(error.toString().contains("private-upstream-details"));assertEquals(status==401?"AI_AUTH_ERROR":status==429?"AI_RATE_LIMITED":"AI_UNAVAILABLE",error.path("code").asText());}
   STATUS.set(200);INVALID.set(true);assertEquals("AI_INVALID_RESPONSE",socket.ask("无内容").path("code").asText());INVALID.set(false);
   DELAY.set(1600);assertEquals("AI_TIMEOUT",socket.ask("超时").path("code").asText());DELAY.set(0);
   assertEquals("done",socket.ask("重试成功").path("type").asText());JsonNode last=null;while(!REQUESTS.isEmpty())last=REQUESTS.poll();assertEquals(2,last.path("messages").size());
   assertEquals(200,http.getForEntity("/getquestiones",String.class).getStatusCodeValue());
  }
 }
 @Test void invalidFramesDoNotCallModelAndLogoutInvalidatesSocket()throws Exception{
  String cookie=login("alice");try(Socket socket=new Socket(cookie)){socket.receive();socket.session.getBasicRemote().sendText("invalid-json");assertEquals("AI_INVALID_INPUT",socket.receive().path("code").asText());assertEquals("AI_INVALID_INPUT",socket.ask("").path("code").asText());assertEquals("AI_INVALID_INPUT",socket.ask(String.join("",Collections.nCopies(2001,"好"))).path("code").asText());assertTrue(REQUESTS.isEmpty());
   HttpHeaders h=new HttpHeaders();h.add("Cookie",cookie);assertEquals(1,http.postForEntity("/logout",new HttpEntity<>(null,h),JsonNode.class).getBody().path("code").asInt());assertTrue(socket.closed.await(3,TimeUnit.SECONDS),"Tomcat should close the authenticated WebSocket when its HTTP session is invalidated");assertTrue(REQUESTS.isEmpty());
  }
  assertEquals(401,http.getForEntity("/api/ai/status",String.class).getStatusCodeValue());assertThrows(DeploymentException.class,()->new Socket(null));
 }
 @Test void missingKeyReportsUnconfiguredWithoutFakeAnswer()throws Exception{
  String original=settings.getApiKey();settings.setApiKey("");try(Socket socket=new Socket(login("alice"))){JsonNode ready=socket.receive();assertFalse(ready.path("configured").asBoolean());assertEquals("AI_NOT_CONFIGURED",socket.ask("你好").path("code").asText());assertTrue(REQUESTS.isEmpty());}finally{settings.setApiKey(original);}
 }
 @Test void firstDeltaArrivesBeforeModelCompletionAndSameSessionRejectsConcurrentRequest()throws Exception{
  HOLD.set(true);try(Socket socket=new Socket(login("alice"))){socket.receive();socket.send("slow","first");assertEquals("start",socket.receive().path("type").asText());JsonNode first=socket.receive();assertEquals("delta",first.path("type").asText());assertEquals("回答:",first.path("content").asText());assertEquals(1,RELEASE.getCount());
   socket.send("overlap","second");JsonNode busy=socket.receive();assertEquals("AI_BUSY",busy.path("code").asText());assertEquals("second",busy.path("requestId").asText());assertEquals(1,REQUESTS.size());RELEASE.countDown();assertEquals("done",socket.finish("first").path("type").asText());
  }finally{RELEASE.countDown();}
 }
 @Test void boundedQueueRejectsAndDisconnectCancelsQueuedAndActiveWork()throws Exception{
  HOLD.set(true);try(Socket first=new Socket(login("alice"));Socket queued=new Socket(login("bob"));Socket third=new Socket(login("carol"))){first.receive();queued.receive();third.receive();first.send("hold","one");assertEquals("start",first.receive().path("type").asText());assertEquals("delta",first.receive().path("type").asText());
   queued.send("should-not-run","two");assertNull(queued.received.poll(200,TimeUnit.MILLISECONDS));third.send("reject","three");assertEquals("AI_QUEUE_FULL",third.receive().path("code").asText());
   queued.close();HOLD.set(false);first.close();assertTrue(DISCONNECTED.await(3,TimeUnit.SECONDS),"Upstream socket should close promptly");assertEquals("done",third.ask("recovered").path("type").asText());assertEquals(2,REQUESTS.size());
  }finally{RELEASE.countDown();}
 }
 @Test void interruptedPartialAnswerIsNotCommitted()throws Exception{
  try(Socket socket=new Socket(login("alice"))){socket.receive();assertEquals("AI_STREAM_INTERRUPTED",socket.ask("partial-failure").path("code").asText());assertEquals("done",socket.ask("after-failure").path("type").asText());REQUESTS.poll();JsonNode next=REQUESTS.poll();assertEquals(2,next.path("messages").size());}
 }

 @Test void upstreamPermitIsIndependentOfExecutorSizeAndReleasedOnAbort()throws Exception{
  HOLD.set(true);ExecutorService workers=Executors.newFixedThreadPool(2);AiWork active=new AiWork("permit-one");CountDownLatch firstDelta=new CountDownLatch(1);
  List<Map<String,String>> messages=Collections.singletonList(new HashMap<String,String>(){{put("role","user");put("content","permit-test");}});
  try{Future<String> result=workers.submit(()->cloud.stream(messages,active,text->firstDelta.countDown()));assertTrue(firstDelta.await(3,TimeUnit.SECONDS));AiFailure busy=assertThrows(AiFailure.class,()->cloud.stream(messages,new AiWork("permit-two"),text->{}));assertEquals("AI_BUSY",busy.getCode());assertEquals(1,REQUESTS.size());active.cancel();ExecutionException stopped=assertThrows(ExecutionException.class,()->result.get(3,TimeUnit.SECONDS));assertEquals("AI_CANCELLED",((AiFailure)stopped.getCause()).getCode());HOLD.set(false);assertFalse(cloud.stream(messages,new AiWork("permit-three"),text->{}).isEmpty());}finally{active.cancel();RELEASE.countDown();workers.shutdownNow();}
 }

}
