package com.lyh.collegenavigation.config;
import com.lyh.collegenavigation.mapper.OutboxRepository;
import com.lyh.collegenavigation.mq.OrderMessaging;
import com.lyh.collegenavigation.service.OrderService;
import com.lyh.collegenavigation.cache.QueryCache;
import com.lyh.collegenavigation.common.DbRows;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.*;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.core.MessageDeliveryMode;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.sql.Timestamp;
@Component
@ConditionalOnProperty(name="backend.jobs.enabled",havingValue="true",matchIfMissing=true)
public class BackendJobs {
 @Value("${backend.jobs.expire.enabled:true}") private boolean expirationScanEnabled=true;
 private final OutboxRepository outbox;private final OrderService orders;private final QueryCache cache;private final RabbitTemplate rabbit;private final boolean messaging;
 public BackendJobs(OutboxRepository outbox,OrderService orders,QueryCache cache,RabbitTemplate rabbit,@Value("${backend.rabbit.enabled:false}")boolean messaging){this.outbox=outbox;this.orders=orders;this.cache=cache;this.rabbit=rabbit;this.messaging=messaging;}
 @Scheduled(fixedDelayString="${backend.jobs.dispatch-ms:2000}")
 public void dispatch(){for(Map<String,Object> raw:outbox.pending(messaging)){
  Map<String,Object> event=DbRows.lower(raw);long id=((Number)event.get("id")).longValue();String type=event.get("event_type").toString();
  if("ORDER_TIMEOUT".equals(type)&&!messaging)continue;
  if(!outbox.claim(id))continue;
  try{
   if("CACHE_INVALIDATE".equals(type)){if(!cache.invalidate(event.get("payload").toString().split(",")))throw new IllegalStateException("Redis unavailable");}
   else if("ORDER_TIMEOUT".equals(type)){
    String number=event.get("payload").toString();
    // The due-date check is authoritative. A duplicate/late event is safe.
    if(orders.expire(number)){outbox.sent(id);continue;}
    Map<String,Object> meta=orders.timeoutMetadata(number);
    if(meta==null||!"PENDING".equals(meta.get("status"))){outbox.sent(id);continue;}
    long ttl=Math.max(1,orders.remainingMillis(number));
    CorrelationData correlation=new CorrelationData(String.valueOf(id));
    rabbit.convertAndSend("",OrderMessaging.WAIT,number,message->{message.getMessageProperties().setExpiration(String.valueOf(ttl));message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);return message;},correlation);
    CorrelationData.Confirm confirm=correlation.getFuture().get(5,TimeUnit.SECONDS);
    if(!confirm.isAck()||correlation.getReturned()!=null)throw new IllegalStateException("RabbitMQ did not confirm routing");
   }else throw new IllegalStateException("Unknown event type");
   outbox.sent(id);
  }catch(Exception e){outbox.retry(id,e.getClass().getSimpleName());}
 }}
 @Scheduled(fixedDelayString="${backend.jobs.expire-ms:15000}")
 public void expire(){if(!expirationScanEnabled)return;for(String number:orders.overdue())orders.expire(number);}
 @Configuration @EnableScheduling public static class Scheduling{}
}
