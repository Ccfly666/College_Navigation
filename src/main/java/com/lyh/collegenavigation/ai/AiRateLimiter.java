package com.lyh.collegenavigation.ai;
import com.lyh.collegenavigation.config.AiSettings;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.core.io.ClassPathResource;
import org.slf4j.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.*;
@Component
public class AiRateLimiter {
 private static final Logger LOG=LoggerFactory.getLogger(AiRateLimiter.class);
 private final StringRedisTemplate redis;private final DefaultRedisScript<List> script;
 private final String prefix;private final int limit;private final long window;
 private final ConcurrentHashMap<String,ArrayDeque<Long>> local=new ConcurrentHashMap<>();
 private final AtomicLong cleanupAt=new AtomicLong();private volatile long retryAt;
 public AiRateLimiter(StringRedisTemplate redis,AiSettings settings,@Value("${backend.cache.scope:${spring.datasource.url:default}}")String scope){
  this.redis=redis;limit=settings.getRateLimit();window=settings.getRateWindowMs();
  if(limit<1||limit>10000||window<50||window>86400000)throw new IllegalArgumentException("AI限流参数无效");
  prefix="college:ai:rate:v1:env_"+digest(scope).substring(0,16)+":";
  script=new DefaultRedisScript<>();script.setLocation(new ClassPathResource("ai/user-rate-limit.lua"));script.setResultType(List.class);
 }
 public Decision allow(String username){
  String key=prefix+digest(username);long now=System.currentTimeMillis();cleanup(now);String source="LOCAL";
  if(System.nanoTime()>=retryAt)try{
   List<?> result=redis.execute(script,Collections.singletonList(key),String.valueOf(window),String.valueOf(limit),UUID.randomUUID().toString());
   if(result==null||result.size()!=2)throw new IllegalStateException("Invalid rate-limit result");
   if(((Number)result.get(0)).longValue()==0)return new Decision(false,((Number)result.get(1)).longValue(),"REDIS");
   source="REDIS";retryAt=0;
  }catch(RuntimeException e){if(System.nanoTime()>=retryAt)LOG.warn("AI Redis limit unavailable; using bounded local window");retryAt=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(5);}
  // Mirror successful permits locally, so an outage does not reset the same user's budget.
  AtomicLong wait=new AtomicLong();local.compute(key,(ignored,queue)->{
   long localNow=System.currentTimeMillis();if(queue==null)queue=new ArrayDeque<>();while(!queue.isEmpty()&&queue.peekFirst()<=localNow-window)queue.removeFirst();
   if(queue.size()>=limit)wait.set(Math.max(1,queue.peekFirst()+window-localNow));else queue.addLast(localNow);return queue;
  });return new Decision(wait.get()==0,wait.get(),source);
 }
 private void cleanup(long now){long next=cleanupAt.get();if(now<next||!cleanupAt.compareAndSet(next,now+window))return;for(String key:local.keySet())local.computeIfPresent(key,(k,q)->{while(!q.isEmpty()&&q.peekFirst()<=now-window)q.removeFirst();return q.isEmpty()?null:q;});}
 private static String digest(String value){try{byte[] bytes=MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));StringBuilder out=new StringBuilder();for(byte b:bytes)out.append(String.format("%02x",b&255));return out.toString();}catch(Exception e){throw new IllegalStateException(e);}}
 public static final class Decision {
  public final boolean allowed;public final long retryAfterMs;public final String source;
  Decision(boolean allowed,long retryAfterMs,String source){this.allowed=allowed;this.retryAfterMs=retryAfterMs;this.source=source;}
 }
}
