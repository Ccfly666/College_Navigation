package com.lyh.collegenavigation.websocket;
import com.fasterxml.jackson.databind.*;
import com.lyh.collegenavigation.ai.*;
import com.lyh.collegenavigation.config.*;
import com.lyh.collegenavigation.controller.*;
import com.lyh.collegenavigation.websocket.GetHttpSessionConfig;
import com.lyh.collegenavigation.websocket.LoginSocketRegistry;
import org.springframework.stereotype.Component;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.support.WebApplicationContextUtils;
import org.slf4j.*;
import javax.servlet.http.HttpSession;
import javax.websocket.*;
import javax.websocket.server.ServerEndpoint;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicReference;
@Component
@ServerEndpoint(value="/AI_chat",configurator=GetHttpSessionConfig.class)
public class AiWebSocket {
 private static final Logger LOG=LoggerFactory.getLogger(AiWebSocket.class);
 private final ObjectMapper json=new ObjectMapper();private final Object sendLock=new Object();
 private final AtomicReference<AiWork> active=new AtomicReference<>();private volatile boolean closed;
 private HttpSession login;private String username;private AiChatService ai;private AiExecutor executor;private AiRateLimiter limiter;private AiChatService.Conversation conversation;private LoginSocketRegistry registry;
 @OnOpen public void open(Session socket,EndpointConfig config)throws IOException{
  socket.setMaxTextMessageBufferSize(32768);socket.setMaxIdleTimeout(300000);
  Object value=config.getUserProperties().get(HttpSession.class.getName());if(!(value instanceof HttpSession)){socket.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY,"请先登录"));return;}login=(HttpSession)value;
  try{Object user=login.getAttribute("user");if(!(user instanceof String))throw new IllegalStateException();username=(String)user;}catch(IllegalStateException e){socket.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY,"请重新登录"));return;}
  WebApplicationContext context=WebApplicationContextUtils.getRequiredWebApplicationContext(login.getServletContext());ai=context.getBean(AiChatService.class);executor=context.getBean(AiExecutor.class);limiter=context.getBean(AiRateLimiter.class);
  conversation=ai.conversation();registry=context.getBean(LoginSocketRegistry.class);
  if(!registry.register(login,username,socket,this::cancel)){cancel();socket.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY,"请重新登录"));return;}
  boolean configured=ai.configured();Map<String,Object> ready=event("ready",null);ready.put("configured",configured);ready.put("model",ai.model());
  ready.put("message",configured?"你好，我是智报未来AI助手，可以咨询专业、选科与志愿填报思路。":"AI服务尚未配置API Key，请联系管理员");send(socket,ready);
 }
 @OnMessage public void message(String text,Session socket)throws IOException{
  String id=UUID.randomUUID().toString();AiWork work=null;
  try{
   JsonNode input;try{input=json.readTree(text);}catch(IOException e){throw new AiFailure("AI_INVALID_INPUT","问题消息必须为有效JSON");}
   if(input==null||!input.path("content").isTextual())throw new AiFailure("AI_INVALID_INPUT","请提供文本问题");
   if(input.has("requestId")){if(!input.path("requestId").isTextual()||!input.path("requestId").asText().matches("[A-Za-z0-9_-]{1,80}"))throw new AiFailure("AI_INVALID_INPUT","请求标识无效");id=input.path("requestId").asText();}
   if(closed||login==null||!Objects.equals(username,login.getAttribute("user")))throw new AiFailure("AUTH_REQUIRED","登录已失效，请重新登录");
   String question=AiChatService.validate(input.path("content").asText());work=new AiWork(id);
   if(!active.compareAndSet(null,work))throw new AiFailure("AI_BUSY","请等待当前回答完成");
   // All authentication and per-user admission checks run before dispatch. Client username is ignored.
   AiRateLimiter.Decision decision=limiter.allow(username);
   if(!decision.allowed){Map<String,Object> error=event("error",id);error.put("code","AI_USER_RATE_LIMIT");error.put("retryAfterMs",decision.retryAfterMs);error.put("message","提问过于频繁，请"+Math.max(1,(decision.retryAfterMs+999)/1000)+"秒后重试");active.compareAndSet(work,null);send(socket,error);return;}
   final AiWork request=work;executor.execute(request,()->generate(socket,request,question));
  }catch(RejectedExecutionException e){if(work!=null)active.compareAndSet(work,null);error(socket,id,"AI_QUEUE_FULL","当前咨询任务已满，请稍后重试");}
  catch(AiFailure e){if(work!=null)active.compareAndSet(work,null);error(socket,id,e.getCode(),e.getMessage());}
  catch(IllegalStateException e){if(work!=null)active.compareAndSet(work,null);error(socket,id,"AUTH_REQUIRED","登录已失效，请重新登录");}
 }
 private void generate(Session socket,AiWork work,String question){
  try{
   work.check();send(socket,event("start",work.id()));
   String answer=ai.generate(conversation,question,work,delta->{Map<String,Object> event=event("delta",work.id());event.put("content",delta);send(socket,event);});
   synchronized(sendLock){work.check();if(closed||!socket.isOpen())throw new AiFailure("AI_CANCELLED","连接已关闭");ai.commit(conversation,question,answer,work);active.compareAndSet(work,null);send(socket,event("done",work.id()));}
  }catch(AiFailure e){if(!work.cancelled()&&!closed)try{synchronized(sendLock){active.compareAndSet(work,null);error(socket,work.id(),e.getCode(),e.getMessage());}}catch(IOException|RuntimeException ignored){work.cancel();}}
  catch(Exception e){LOG.warn("AiWebSocket generation failed: {}",e.getClass().getSimpleName());if(!work.cancelled()&&!closed)try{synchronized(sendLock){active.compareAndSet(work,null);error(socket,work.id(),"AI_UNAVAILABLE","AI服务暂时不可用，请稍后重试");}}catch(IOException|RuntimeException ignored){work.cancel();}}
  finally{active.compareAndSet(work,null);}
 }
 private Map<String,Object> event(String type,String id){Map<String,Object> event=new LinkedHashMap<>();event.put("type",type);if(id!=null)event.put("requestId",id);return event;}
 private void error(Session socket,String id,String code,String message)throws IOException{Map<String,Object> event=event("error",id);event.put("code",code);event.put("message",message);send(socket,event);}
 private void send(Session socket,Object event)throws IOException{synchronized(sendLock){if(closed||!socket.isOpen())throw new AiFailure("AI_CANCELLED","连接已关闭");socket.getBasicRemote().sendText(json.writeValueAsString(event));}}
 private void cancel(){closed=true;AiWork work=active.getAndSet(null);if(work!=null)work.cancel();if(conversation!=null)conversation.clear();}
 @OnClose public void close(Session socket){cancel();if(registry!=null)registry.remove(socket);}
 @OnError public void failure(Session socket,Throwable error){LOG.warn("AiWebSocket WebSocket error: {}",error.getClass().getSimpleName());cancel();if(registry!=null)registry.remove(socket);}
}
