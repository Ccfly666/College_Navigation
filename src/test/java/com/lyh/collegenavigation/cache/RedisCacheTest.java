package com.lyh.collegenavigation.cache;
import com.fasterxml.jackson.core.type.TypeReference;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
@EnabledIfEnvironmentVariable(named="COLLEGE_REDIS_TEST",matches="true")
class RedisCacheTest {
 static LettuceConnectionFactory factory;static StringRedisTemplate template;static StringRedisStore store;
 final List<String> namespaces=new ArrayList<>();
 @BeforeAll static void connect(){factory=new LettuceConnectionFactory("127.0.0.1",6389);factory.afterPropertiesSet();template=new StringRedisTemplate(factory);template.afterPropertiesSet();assertEquals("PONG",template.getConnectionFactory().getConnection().ping());store=new StringRedisStore(template);}
 @AfterAll static void close(){factory.destroy();}
 @AfterEach void cleanup(){for(String name:namespaces){Set<String> keys=template.keys(StringRedisStore.prefix(name)+"*");if(keys!=null&&!keys.isEmpty())template.delete(keys);}}
 String namespace(){String name="test_"+UUID.randomUUID().toString().replace("-","");namespaces.add(name);return name;}
 final TypeReference<Map<String,Object>> MAP=new TypeReference<Map<String,Object>>(){};
 @Test void actualRedisCachesResultsAndJittersTtl(){String ns=namespace();QueryCache cache=new QueryCache(store,true);AtomicInteger loads=new AtomicInteger();Map<String,Object> first=cache.get(ns,"x",MAP,Duration.ofSeconds(300),()->{loads.incrementAndGet();return Collections.singletonMap("id",1);});Map<String,Object> second=cache.get(ns,"x",MAP,Duration.ofSeconds(300),()->{loads.incrementAndGet();return Collections.singletonMap("id",2);});assertEquals(first,second);assertEquals(1,loads.get());String key=template.keys(StringRedisStore.prefix(ns)+"data:*").iterator().next();Long ttl=template.getExpire(key);assertTrue(ttl>=299&&ttl<=375);assertEquals(1,cache.metrics().get("hits"));}
 @Test void absentProductsUseShortNegativeCache(){String ns=namespace();QueryCache cache=new QueryCache(store,true);AtomicInteger loads=new AtomicInteger();for(int i=0;i<2;i++)assertNull(cache.get(ns,"missing",MAP,Duration.ofMinutes(5),()->{loads.incrementAndGet();return null;}));assertEquals(1,loads.get());String key=template.keys(StringRedisStore.prefix(ns)+"data:*").iterator().next();assertTrue(template.getExpire(key)<=15);assertEquals(1,cache.metrics().get("negativeHits"));}
 @Test void concurrentHotMissesLoadDatabaseOnce()throws Exception{String ns=namespace();QueryCache cache=new QueryCache(store,true);AtomicInteger loads=new AtomicInteger();ExecutorService pool=Executors.newFixedThreadPool(12);CountDownLatch start=new CountDownLatch(1);List<Future<Map<String,Object>>> work=new ArrayList<>();for(int i=0;i<12;i++)work.add(pool.submit(()->{start.await();return cache.get(ns,"hot",MAP,Duration.ofMinutes(5),()->{loads.incrementAndGet();try{Thread.sleep(100);}catch(InterruptedException e){Thread.currentThread().interrupt();}return Collections.singletonMap("id",1);});}));start.countDown();for(Future<?> f:work)assertNotNull(f.get(5,TimeUnit.SECONDS));pool.shutdownNow();assertEquals(1,loads.get());}
 @Test void invalidationPreventsInFlightOldValueRepopulation()throws Exception{String ns=namespace();QueryCache cache=new QueryCache(store,true);CountDownLatch entered=new CountDownLatch(1),release=new CountDownLatch(1);ExecutorService pool=Executors.newSingleThreadExecutor();Future<?> old=pool.submit(()->cache.get(ns,"same",MAP,Duration.ofMinutes(5),()->{entered.countDown();try{release.await();}catch(InterruptedException e){Thread.currentThread().interrupt();}return Collections.singletonMap("id",1);}));assertTrue(entered.await(3,TimeUnit.SECONDS));assertTrue(cache.invalidate(ns));release.countDown();old.get(3,TimeUnit.SECONDS);Map<String,Object> current=cache.get(ns,"same",MAP,Duration.ofMinutes(5),()->Collections.singletonMap("id",2));assertEquals(2,current.get("id"));pool.shutdownNow();}
 @Test void lockCannotBeReleasedByAnotherToken(){String ns=namespace();String key=StringRedisStore.prefix(ns)+"lock";assertTrue(store.lock(key,"owner",Duration.ofSeconds(5)));store.unlock(key,"intruder");assertEquals("owner",store.get(key));store.unlock(key,"owner");assertNull(store.get(key));}
 @Test void invalidationPhysicallyDeletesRegisteredKeys(){String ns=namespace();QueryCache cache=new QueryCache(store,true);cache.get(ns,"x",MAP,Duration.ofMinutes(5),()->Collections.singletonMap("id",1));assertFalse(template.keys(StringRedisStore.prefix(ns)+"data:*").isEmpty());assertTrue(cache.invalidate(ns));assertTrue(template.keys(StringRedisStore.prefix(ns)+"data:*").isEmpty());}
}
