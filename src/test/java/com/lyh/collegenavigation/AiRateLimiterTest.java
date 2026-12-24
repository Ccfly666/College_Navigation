package com.lyh.collegenavigation;
import com.lyh.collegenavigation.ai.*;
import com.lyh.collegenavigation.config.*;
import com.lyh.collegenavigation.controller.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.redis.connection.*;
import org.springframework.data.redis.connection.lettuce.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import io.lettuce.core.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
@EnabledIfEnvironmentVariable(named="COLLEGE_REDIS_TEST",matches="true")
class AiRateLimiterTest {
 static LettuceConnectionFactory factory;static StringRedisTemplate redis;
 @BeforeAll static void connect(){factory=new LettuceConnectionFactory("127.0.0.1",6389);factory.afterPropertiesSet();redis=new StringRedisTemplate(factory);redis.afterPropertiesSet();assertEquals("PONG",factory.getConnection().ping());}
 @AfterAll static void close(){factory.destroy();}
 AiSettings settings(int limit,long window){AiSettings s=new AiSettings();s.setRateLimit(limit);s.setRateWindowMs(window);return s;}
 String scope(){return "test-ai-"+UUID.randomUUID();}
 @Test void realLuaEnforcesPerUserLimitAndEnvironmentIsolation(){String scope=scope();AiSettings s=settings(5,1000);AiRateLimiter limiter=new AiRateLimiter(redis,s,scope);for(int i=0;i<5;i++){AiRateLimiter.Decision result=limiter.allow("alice");assertTrue(result.allowed);assertEquals("REDIS",result.source);}AiRateLimiter.Decision rejected=limiter.allow("alice");assertFalse(rejected.allowed);assertTrue(rejected.retryAfterMs>0);assertTrue(limiter.allow("bob").allowed);assertTrue(new AiRateLimiter(redis,s,scope+"other-db").allow("alice").allowed);}
 @Test void realLuaWindowAndTtlExpire()throws Exception{Set<String> before=redis.keys("college:ai:rate:v1:*");AiRateLimiter limiter=new AiRateLimiter(redis,settings(2,150),scope());assertTrue(limiter.allow("alice").allowed);assertTrue(limiter.allow("alice").allowed);assertFalse(limiter.allow("alice").allowed);Set<String> keys=redis.keys("college:ai:rate:v1:*");keys.removeAll(before);assertEquals(1,keys.size());String key=keys.iterator().next();assertTrue(redis.getExpire(key,TimeUnit.MILLISECONDS)>0);Thread.sleep(190);assertFalse(redis.hasKey(key));assertTrue(limiter.allow("alice").allowed);}
 @Test void concurrentLuaNeverGrantsMoreThanLimitAcrossAppInstances()throws Exception{
  String scope=scope();AiSettings s=settings(5,10000);AiRateLimiter one=new AiRateLimiter(redis,s,scope),two=new AiRateLimiter(redis,s,scope);ExecutorService workers=Executors.newFixedThreadPool(16);CountDownLatch start=new CountDownLatch(1);List<Future<Boolean>> requests=new ArrayList<>();
  try{for(int i=0;i<32;i++){final int n=i;requests.add(workers.submit(()->{start.await();return(n%2==0?one:two).allow("same-user").allowed;}));}start.countDown();int permits=0;for(Future<Boolean> r:requests)if(r.get(5,TimeUnit.SECONDS))permits++;assertEquals(5,permits);}finally{workers.shutdownNow();}
 }
 @Test void unreachableRedisFallsBackToBoundedLocalUserWindows()throws Exception{
  RedisStandaloneConfiguration server=new RedisStandaloneConfiguration("127.0.0.1",6390);
  LettuceClientConfiguration client=LettuceClientConfiguration.builder().commandTimeout(Duration.ofMillis(150)).clientOptions(ClientOptions.builder().socketOptions(SocketOptions.builder().connectTimeout(Duration.ofMillis(150)).build()).build()).build();
  LettuceConnectionFactory unavailable=new LettuceConnectionFactory(server,client);unavailable.afterPropertiesSet();StringRedisTemplate missing=new StringRedisTemplate(unavailable);missing.afterPropertiesSet();
  try{AiRateLimiter fallback=new AiRateLimiter(missing,settings(2,150),scope());AiRateLimiter.Decision first=fallback.allow("alice");assertTrue(first.allowed);assertEquals("LOCAL",first.source);assertTrue(fallback.allow("alice").allowed);assertFalse(fallback.allow("alice").allowed);assertTrue(fallback.allow("bob").allowed);Thread.sleep(190);assertTrue(fallback.allow("alice").allowed);}finally{unavailable.destroy();}
 }
 @Test void fallbackRetainsPermitsGrantedBeforeRedisFailure(){LettuceConnectionFactory own=new LettuceConnectionFactory("127.0.0.1",6389);own.afterPropertiesSet();StringRedisTemplate template=new StringRedisTemplate(own);template.afterPropertiesSet();AiRateLimiter limiter=new AiRateLimiter(template,settings(2,5000),scope());assertTrue(limiter.allow("alice").allowed);assertTrue(limiter.allow("alice").allowed);own.destroy();AiRateLimiter.Decision rejected=limiter.allow("alice");assertFalse(rejected.allowed);assertEquals("LOCAL",rejected.source);}

}
