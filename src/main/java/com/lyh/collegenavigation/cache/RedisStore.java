package com.lyh.collegenavigation.cache;
import java.time.Duration;
public interface RedisStore {
 String get(String key);
 boolean lock(String key,String token,Duration ttl);
 void unlock(String key,String token);
 boolean putIfEpoch(String namespace,String epoch,String key,String value,Duration ttl);
 void invalidate(String namespace);
}
