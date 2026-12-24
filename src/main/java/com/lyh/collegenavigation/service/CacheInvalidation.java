package com.lyh.collegenavigation.service;
import com.lyh.collegenavigation.mapper.OutboxRepository;
import com.lyh.collegenavigation.cache.QueryCache;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.*;
@Component
public class CacheInvalidation {
 private final QueryCache cache;private final OutboxRepository outbox;
 public CacheInvalidation(QueryCache cache,OutboxRepository outbox){this.cache=cache;this.outbox=outbox;}
 public void record(String... namespaces){String payload=String.join(",",namespaces);long id=outbox.record("CACHE_INVALIDATE",payload,payload);
  Runnable action=()->{if(cache.invalidate(namespaces))outbox.sent(id);};
  if(TransactionSynchronizationManager.isActualTransactionActive())TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){@Override public void afterCommit(){try{action.run();}catch(Exception ignored){}}});
  else action.run();
 }
}
