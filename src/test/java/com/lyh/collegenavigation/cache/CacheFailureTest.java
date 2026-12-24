package com.lyh.collegenavigation.cache;
import com.fasterxml.jackson.core.type.TypeReference;
import org.junit.jupiter.api.Test;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class CacheFailureTest {
 final TypeReference<Map<String,Object>> TYPE=new TypeReference<Map<String,Object>>(){};
 @Test void redisOutageFallsBackAndOpensShortCircuit(){RedisStore redis=mock(RedisStore.class);when(redis.get(anyString())).thenThrow(new IllegalStateException("offline"));QueryCache cache=new QueryCache(redis,true);AtomicInteger n=new AtomicInteger();for(int i=0;i<2;i++)cache.get("test","x",TYPE,Duration.ofMinutes(1),()->{n.incrementAndGet();return Collections.singletonMap("id",1);});assertEquals(2,n.get());verify(redis,times(1)).get(anyString());}
 @Test void failedCacheWriteNeverRepeatsSuccessfulSql(){RedisStore redis=mock(RedisStore.class);when(redis.lock(anyString(),anyString(),any())).thenReturn(true);when(redis.putIfEpoch(anyString(),anyString(),anyString(),anyString(),any())).thenThrow(new IllegalStateException("offline"));QueryCache cache=new QueryCache(redis,true);AtomicInteger n=new AtomicInteger();cache.get("test","x",TYPE,Duration.ofMinutes(1),()->{n.incrementAndGet();return Collections.singletonMap("id",1);});assertEquals(1,n.get());}
 @Test void loaderFailureIsPropagatedWithoutRetry(){RedisStore redis=mock(RedisStore.class);when(redis.lock(anyString(),anyString(),any())).thenReturn(true);QueryCache cache=new QueryCache(redis,true);AtomicInteger n=new AtomicInteger();assertThrows(IllegalArgumentException.class,()->cache.get("test","x",TYPE,Duration.ofMinutes(1),()->{n.incrementAndGet();throw new IllegalArgumentException("database validation");}));assertEquals(1,n.get());}
 @Test void databaseScopesCannotReadEachOthersKeys(){RedisStore redis=mock(RedisStore.class);when(redis.lock(anyString(),anyString(),any())).thenReturn(true);QueryCache a=new QueryCache(redis,true),b=new QueryCache(redis,true);org.springframework.test.util.ReflectionTestUtils.setField(a,"scope","jdbc:mysql://localhost/stage_a");org.springframework.test.util.ReflectionTestUtils.setField(b,"scope","jdbc:mysql://localhost/main");a.get("catalog","same",TYPE,Duration.ofMinutes(1),()->Collections.singletonMap("id",1));b.get("catalog","same",TYPE,Duration.ofMinutes(1),()->Collections.singletonMap("id",2));org.mockito.ArgumentCaptor<String> namespaces=org.mockito.ArgumentCaptor.forClass(String.class);verify(redis,times(2)).putIfEpoch(namespaces.capture(),anyString(),anyString(),anyString(),any());assertNotEquals(namespaces.getAllValues().get(0),namespaces.getAllValues().get(1));}

}
