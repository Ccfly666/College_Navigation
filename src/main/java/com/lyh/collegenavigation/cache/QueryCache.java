package com.lyh.collegenavigation.cache;
import com.lyh.collegenavigation.common.PageResult;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Supplier;
@Service
public class QueryCache {
 private final RedisStore redis;
 private final ObjectMapper json=new ObjectMapper().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
 private final boolean enabled;
 @Value("${backend.cache.scope:${spring.datasource.url}}") private String scope;
 private volatile long retryAt;
 private final LongAdder hits=new LongAdder(),misses=new LongAdder(),loads=new LongAdder(),failures=new LongAdder(),busy=new LongAdder(),negativeHits=new LongAdder();
 public QueryCache(RedisStore redis,@Value("${backend.cache.enabled:true}") boolean enabled){this.redis=redis;this.enabled=enabled;}
 public <T> T get(String namespace,Object identity,TypeReference<T> type,Duration ttl,Supplier<T> loader){
  if(!enabled || System.nanoTime()<retryAt)return load(loader);
  namespace=scoped(namespace);
  String key=null,token=UUID.randomUUID().toString();boolean locked=false;
  try {
   String epoch=redis.get(StringRedisStore.prefix(namespace)+"epoch");if(epoch==null)epoch="0";
   key=StringRedisStore.prefix(namespace)+"data:"+epoch+":"+digest(json.writeValueAsString(identity));
   String cached=redis.get(key);if(cached!=null){hits.increment();return decode(cached,type);}
   misses.increment();
   long deadline=System.nanoTime()+Duration.ofMillis(800).toNanos();
   do {
    locked=redis.lock(key+":lock",token,Duration.ofSeconds(30));
    if(locked)break;
    cached=redis.get(key);if(cached!=null){hits.increment();return decode(cached,type);}
    if(System.nanoTime()>=deadline){busy.increment();throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"热点查询正在刷新，请稍后重试");}
    try{Thread.sleep(20);}catch(InterruptedException e){Thread.currentThread().interrupt();throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"请求已中断");}
   }while(true);
   cached=redis.get(key);if(cached!=null){hits.increment();return decode(cached,type);}
   T value;try{value=load(loader);}catch(RuntimeException e){throw new LoaderFailure(e);}
   boolean empty=value==null || value instanceof Collection && ((Collection<?>)value).isEmpty() || value instanceof PageResult && ((PageResult<?>)value).getTotal()==0;
   Map<String,Object> envelope=new LinkedHashMap<>();envelope.put("empty",empty);envelope.put("payload",value);
   Duration lifetime=empty?Duration.ofSeconds(15):jitter(ttl);
   try{redis.putIfEpoch(namespace,epoch,key,json.writeValueAsString(envelope),lifetime);}catch(Exception e){failures.increment();retryAt=System.nanoTime()+Duration.ofSeconds(5).toNanos();}
   return value;
  }catch(LoaderFailure e){throw e.original;}catch(ResponseStatusException e){throw e;}
   catch(Exception e){failures.increment();retryAt=System.nanoTime()+Duration.ofSeconds(5).toNanos();return load(loader);}
  finally{if(locked&&key!=null)try{redis.unlock(key+":lock",token);}catch(Exception ignored){}}
 }
 private static class LoaderFailure extends RuntimeException{final RuntimeException original;LoaderFailure(RuntimeException e){original=e;}}
 private <T>T decode(String value,TypeReference<T> type)throws java.io.IOException{
  JsonNode node=json.readTree(value);if(node.path("empty").asBoolean())negativeHits.increment();
  return json.convertValue(node.get("payload"),json.getTypeFactory().constructType(type));
 }
 private <T>T load(Supplier<T> loader){loads.increment();return loader.get();}
 public boolean invalidate(String... namespaces){
  if(!enabled)return true;
  if(System.nanoTime()<retryAt)return false;
  try{for(String namespace:namespaces)redis.invalidate(scoped(namespace));retryAt=0;return true;}
  catch(Exception e){failures.increment();retryAt=System.nanoTime()+Duration.ofSeconds(5).toNanos();return false;}
 }
 public static Duration jitter(Duration base){long millis=Math.max(1000,base.toMillis());return Duration.ofMillis(millis+ThreadLocalRandom.current().nextLong(Math.max(1,millis/4)));}
 private static String digest(String value)throws Exception{byte[] b=MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));StringBuilder s=new StringBuilder();for(byte v:b)s.append(String.format("%02x",v&255));return s.toString();}
 private String scoped(String namespace){if(scope==null||scope.isEmpty())return namespace;try{return "env_"+digest(scope).substring(0,16)+"_"+namespace;}catch(Exception e){throw new IllegalStateException(e);}}
 public Map<String,Long> metrics(){Map<String,Long> m=new LinkedHashMap<>();m.put("hits",hits.sum());m.put("negativeHits",negativeHits.sum());m.put("misses",misses.sum());m.put("databaseLoads",loads.sum());m.put("redisFailures",failures.sum());m.put("busyRejected",busy.sum());return m;}
}
