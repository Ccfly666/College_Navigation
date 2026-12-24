package com.lyh.collegenavigation.cache;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import java.util.*;
import java.time.Duration;
@Component
public class StringRedisStore implements RedisStore {
 private final StringRedisTemplate redis;
 public StringRedisStore(StringRedisTemplate redis){this.redis=redis;}
 static String prefix(String namespace){return "cn:v2:{"+namespace+"}:";}
 private static final DefaultRedisScript<Long> RELEASE=new DefaultRedisScript<>("if redis.call('get',KEYS[1]) == ARGV[1] then return redis.call('del',KEYS[1]) else return 0 end",Long.class);
 private static final DefaultRedisScript<Long> WRITE=new DefaultRedisScript<>(
 "if (redis.call('get',KEYS[1]) or '0') ~= ARGV[1] then return 0 end; redis.call('psetex',KEYS[2],ARGV[3],ARGV[2]); redis.call('sadd',KEYS[3],KEYS[2]); redis.call('expire',KEYS[3],172800); return 1",Long.class);
 private static final DefaultRedisScript<Long> INVALIDATE=new DefaultRedisScript<>(
 "local v=redis.call('incr',KEYS[1]); local keys=redis.call('smembers',KEYS[2]); for _,k in ipairs(keys) do redis.call('del',k) end; redis.call('del',KEYS[2]); return v",Long.class);
 public String get(String key){return redis.opsForValue().get(key);}
 public boolean lock(String key,String token,Duration ttl){return Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key,token,ttl));}
 public void unlock(String key,String token){redis.execute(RELEASE,Collections.singletonList(key),token);}
 public boolean putIfEpoch(String namespace,String epoch,String key,String value,Duration ttl){return Long.valueOf(1).equals(redis.execute(WRITE,Arrays.asList(prefix(namespace)+"epoch",key,prefix(namespace)+"keys"),epoch,value,String.valueOf(ttl.toMillis())));}
 public void invalidate(String namespace){redis.execute(INVALIDATE,Arrays.asList(prefix(namespace)+"epoch",prefix(namespace)+"keys"));}
}
