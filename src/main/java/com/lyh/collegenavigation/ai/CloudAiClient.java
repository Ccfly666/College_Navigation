package com.lyh.collegenavigation.ai;
import com.lyh.collegenavigation.config.AiSettings;
import com.fasterxml.jackson.databind.*;
import org.springframework.stereotype.Component;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.*;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.*;
import org.apache.http.conn.ConnectTimeoutException;
import org.apache.http.util.EntityUtils;
import javax.annotation.PreDestroy;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Semaphore;
@Component
public class CloudAiClient {
 private final AiSettings settings;private final CloseableHttpClient http;private final Semaphore slots;
 private final ObjectMapper json=new ObjectMapper();
 public CloudAiClient(AiSettings settings){
  this.settings=settings;URI uri=URI.create(settings.getEndpoint());boolean loopback="127.0.0.1".equals(uri.getHost())||"localhost".equals(uri.getHost());
  if(uri.getHost()==null||uri.getUserInfo()!=null||(!"https".equals(uri.getScheme())&&!(loopback&&"http".equals(uri.getScheme()))))throw new IllegalArgumentException("AI云端地址必须使用HTTPS");
  if(settings.getModel()==null||settings.getModel().trim().isEmpty()||settings.getMaxTokens()<1||settings.getMaxTokens()>8192||settings.getHistoryTurns()<1||settings.getHistoryTurns()>20||settings.getMaxConcurrent()<1||settings.getMaxConcurrent()>10||settings.getConnectTimeoutMs()<1||settings.getReadTimeoutMs()<1)throw new IllegalArgumentException("AI模型或请求限制配置无效");
  RequestConfig config=RequestConfig.custom().setConnectTimeout(settings.getConnectTimeoutMs()).setSocketTimeout(settings.getReadTimeoutMs()).setConnectionRequestTimeout(settings.getConnectTimeoutMs()).build();
  http=HttpClients.custom().setDefaultRequestConfig(config).setMaxConnTotal(settings.getMaxConcurrent()).setMaxConnPerRoute(settings.getMaxConcurrent()).disableAutomaticRetries().disableRedirectHandling().build();slots=new Semaphore(settings.getMaxConcurrent());
 }
 public String model(){return settings.getModel();}
 public boolean configured(){try{return !key().isEmpty();}catch(AiFailure ignored){return false;}}
 private String key(){
  String value=settings.getApiKey();
  if(value==null||value.trim().isEmpty())try{
   Path path=Paths.get(settings.getApiKeyFile());if(!Files.exists(path))return "";
   if(Files.size(path)>4096)throw new AiFailure("AI_CONFIG_ERROR","AI密钥文件格式有误，请联系管理员");
   value=new String(Files.readAllBytes(path),StandardCharsets.UTF_8);
  }catch(IOException|InvalidPathException e){throw new AiFailure("AI_CONFIG_ERROR","无法读取AI密钥配置，请联系管理员");}
  value=value.replace("\uFEFF","").trim();if(value.chars().anyMatch(c->c<=32||c>=127))throw new AiFailure("AI_CONFIG_ERROR","AI密钥文件只能保存一行密钥");return value;
 }
 public interface DeltaSink {void accept(String text)throws IOException;}
 public String complete(List<Map<String,String>> messages){return stream(messages,new AiWork(UUID.randomUUID().toString()),text->{});}
 public String stream(List<Map<String,String>> messages,AiWork work,DeltaSink sink){
  return turn(messages,Collections.emptyList(),work,sink).answer;
 }
 /** Shared transport for plain chat and provider-native function calling. */
 public ModelTurn turn(List<?> messages,List<?> tools,AiWork work,DeltaSink sink){
  work.check();String key=key();if(key.isEmpty())throw new AiFailure("AI_NOT_CONFIGURED","AI服务尚未配置API Key，请联系管理员");
  if(!slots.tryAcquire())throw new AiFailure("AI_BUSY","当前模型并发已满，请稍后重试");
  HttpPost post=new HttpPost(settings.getEndpoint());
  try{
   work.bind(post);post.setHeader("Authorization","Bearer "+key);post.setHeader("Accept","text/event-stream");
   Map<String,Object> body=new LinkedHashMap<>();body.put("model",settings.getModel());body.put("messages",messages);body.put("stream",true);body.put("max_tokens",settings.getMaxTokens());
   if(!tools.isEmpty()){body.put("tools",tools);body.put("tool_choice","auto");}
   if(settings.isDisableThinking())body.put("thinking",Collections.singletonMap("type","disabled"));
   post.setEntity(new StringEntity(json.writeValueAsString(body),org.apache.http.entity.ContentType.APPLICATION_JSON));
   try(CloseableHttpResponse response=http.execute(post)){
    int status=response.getStatusLine().getStatusCode();if(status!=200){String raw=response.getEntity()==null?"":EntityUtils.toString(response.getEntity(),StandardCharsets.UTF_8);JsonNode error=null;try{error=json.readTree(raw);}catch(IOException ignored){}throw upstreamFailure(status,error);}
    if(response.getEntity()==null||response.getEntity().getContentType()==null||!response.getEntity().getContentType().getValue().toLowerCase(Locale.ROOT).contains("text/event-stream"))throw new AiFailure("AI_INVALID_RESPONSE","云端未返回有效流式响应");
    StreamState state=new StreamState(!tools.isEmpty());StringBuilder event=new StringBuilder();
    try(BufferedReader reader=new BufferedReader(new InputStreamReader(response.getEntity().getContent(),StandardCharsets.UTF_8))){
     String line;while((line=reader.readLine())!=null){
      work.check();if(line.startsWith("\uFEFF"))line=line.substring(1);
      if(line.isEmpty()){if(event.length()>0){boolean end=event(event.toString(),state,sink,work);event.setLength(0);if(end)break;}}
      else if(line.startsWith("data:")){if(event.length()>0)event.append('\n');event.append(line.substring(5).replaceFirst("^ ",""));if(event.length()>131072)throw new AiFailure("AI_INVALID_RESPONSE","云端数据片段过长");}
     }
     if(event.length()>0)event(event.toString(),state,sink,work);
    }
    work.check();if(!state.finished||(state.answer.length()==0&&state.calls.isEmpty()))throw new AiFailure("AI_STREAM_INTERRUPTED","回答未完整结束，请重试");return new ModelTurn(state.answer.toString(),state.toolCalls());
   }
  }catch(SocketTimeoutException|ConnectTimeoutException e){work.check();throw new AiFailure("AI_TIMEOUT","AI回答超时，请稍后重试");}
  catch(IOException e){work.check();throw new AiFailure("AI_CONNECTION_ERROR","AI流式连接中断，请稍后重试");}
  finally{work.unbind(post);post.releaseConnection();slots.release();}
 }
 private boolean event(String data,StreamState state,DeltaSink sink,AiWork work)throws IOException{
  if("[DONE]".equals(data.trim())){if(!state.finished)throw new AiFailure("AI_STREAM_INTERRUPTED","回答未完整结束，请重试");return true;}
  JsonNode chunk;try{chunk=json.readTree(data);}catch(IOException e){throw new AiFailure("AI_INVALID_RESPONSE","云端数据片段格式异常，请重试");}
  if(chunk==null)throw new AiFailure("AI_INVALID_RESPONSE","云端数据片段格式异常，请重试");
  if(chunk.hasNonNull("error"))throw upstreamFailure(200,chunk);
  JsonNode choice=chunk.path("choices").path(0),content=choice.path("delta").path("content");
  JsonNode toolCalls=choice.path("delta").path("tool_calls");
  if(toolCalls.isArray()){
   if(!state.allowTools||state.finished)throw new AiFailure("AI_INVALID_RESPONSE","云端返回了意外的工具调用");
   for(int i=0;i<toolCalls.size();i++){
    JsonNode call=toolCalls.get(i);int index=call.path("index").asInt(i);
    if(index<0||index>15)throw new AiFailure("AI_INVALID_RESPONSE","云端工具调用索引无效");
    Part part=state.calls.computeIfAbsent(index,ignored->new Part());
    if(call.hasNonNull("id"))part.id=call.path("id").asText();
    String name=call.path("function").path("name").asText("");
    if(!name.isEmpty()&&part.name.indexOf(name)<0)part.name.append(name);
    part.arguments.append(call.path("function").path("arguments").asText(""));
    if(part.name.length()>64||part.arguments.length()>16384)throw new AiFailure("AI_INVALID_RESPONSE","工具调用参数过长");
   }
  }
  if(content.isTextual()&&!content.asText().isEmpty()){
   if(state.finished)throw new AiFailure("AI_INVALID_RESPONSE","云端结束标记后仍返回文本");
   String text=content.asText();if(state.answer.length()+text.length()>65536)throw new AiFailure("AI_OUTPUT_LIMIT","回答过长，请缩短问题后重试");
   work.check();sink.accept(text);state.answer.append(text);
  }
  if(choice.hasNonNull("finish_reason")){if(!"stop".equals(choice.path("finish_reason").asText())&&!(state.allowTools&&"tool_calls".equals(choice.path("finish_reason").asText())&&!state.calls.isEmpty()))throw new AiFailure("AI_INCOMPLETE_ANSWER","回答因长度或模型限制未完成，请缩短问题后重试");state.finished=true;}
  return false;
 }
 private AiFailure upstreamFailure(int status,JsonNode error){
  String code=error==null?"":error.path("error").path("code").asText();
  if("1113".equals(code))return new AiFailure("AI_QUOTA_EXCEEDED","AI账户额度不足，请联系管理员");
  if("1305".equals(code))return new AiFailure("AI_OVERLOADED","云端模型繁忙，请稍后重试");
  if(status==401||status==403||"1315".equals(code))return new AiFailure("AI_AUTH_ERROR","AI密钥或模型权限无效，请联系管理员");
  if(status==429)return new AiFailure("AI_RATE_LIMITED","云端模型当前限流，请稍后重试");
  if(status==400||status==402)return new AiFailure("AI_REQUEST_REJECTED","云端拒绝请求，请检查模型权限或账户额度");
  return new AiFailure("AI_UNAVAILABLE","云端AI服务暂时不可用，请稍后重试");
 }
 public static final class ModelTurn {
  public final String answer;
  public final List<ToolCall> calls;
  public ModelTurn(String answer,List<ToolCall> calls){this.answer=answer;this.calls=calls;}
 }
 public static final class ToolCall {
  public final String id,name,arguments;
  public ToolCall(String id,String name,String arguments){this.id=id;this.name=name;this.arguments=arguments;}
 }
 private static final class Part {
  String id;
  final StringBuilder name=new StringBuilder(),arguments=new StringBuilder();
 }
 private static final class StreamState {
  final StringBuilder answer=new StringBuilder();
  final Map<Integer,Part> calls=new TreeMap<>();
  final boolean allowTools;
  boolean finished;
  StreamState(boolean allowTools){this.allowTools=allowTools;}
  List<ToolCall> toolCalls(){
   List<ToolCall> out=new ArrayList<>();Set<String> ids=new HashSet<>();
   for(Map.Entry<Integer,Part> entry:calls.entrySet()){
    int index=entry.getKey();Part part=entry.getValue();
    if(part.name.length()==0)throw new AiFailure("AI_INVALID_RESPONSE","云端工具调用标识无效");
    String id=part.id==null?"call_"+index:part.id;
    if(!id.matches("[A-Za-z0-9_-]{1,128}")||!ids.add(id))throw new AiFailure("AI_INVALID_RESPONSE","云端工具调用标识无效");
    out.add(new ToolCall(id,part.name.toString(),part.arguments.toString()));
   }
   return out;
  }
 }
 @PreDestroy public void close(){try{http.close();}catch(IOException ignored){}}
}
