package com.lyh.collegenavigation;
import com.lyh.collegenavigation.config.*;
import com.lyh.collegenavigation.controller.*;
import com.lyh.collegenavigation.dto.*;
import com.lyh.collegenavigation.mapper.*;
import com.lyh.collegenavigation.mq.*;
import com.lyh.collegenavigation.security.*;
import com.lyh.collegenavigation.service.*;
import com.lyh.collegenavigation.cache.QueryCache;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.core.*;
import org.junit.jupiter.api.Test;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class OutboxDispatchTest {
 Map<String,Object> event(String type){Map<String,Object> event=new HashMap<>();event.put("id",1L);event.put("event_type",type);event.put("payload",type.equals("ORDER_TIMEOUT")?"order-1":"catalog");return event;}
 @Test void confirmedPublicationCarriesTtlAndPersistence()throws Exception{
  OutboxRepository outbox=mock(OutboxRepository.class);OrderService orders=mock(OrderService.class);QueryCache cache=mock(QueryCache.class);RabbitTemplate rabbit=mock(RabbitTemplate.class);LocalDateTime now=LocalDateTime.of(2026,12,8,12,0);when(outbox.pending(true)).thenReturn(Collections.singletonList(event("ORDER_TIMEOUT")));when(outbox.claim(1)).thenReturn(true);when(outbox.now()).thenReturn(now);when(orders.remainingMillis("order-1")).thenReturn(60000L);Map<String,Object> meta=new HashMap<>();meta.put("status","PENDING");meta.put("expires_at",Timestamp.valueOf(now.plusMinutes(1)));when(orders.timeoutMetadata("order-1")).thenReturn(meta);
  doAnswer(call->{MessagePostProcessor processor=call.getArgument(3);Message message=processor.postProcessMessage(new Message(new byte[0]));assertEquals("60000",message.getMessageProperties().getExpiration());assertEquals(MessageDeliveryMode.PERSISTENT,message.getMessageProperties().getDeliveryMode());CorrelationData correlation=call.getArgument(4);correlation.getFuture().set(new CorrelationData.Confirm(true,null));return null;}).when(rabbit).convertAndSend(eq(""),eq(OrderMessaging.WAIT),eq("order-1"),any(MessagePostProcessor.class),any(CorrelationData.class));
  new BackendJobs(outbox,orders,cache,rabbit,true).dispatch();verify(outbox).sent(1);verify(outbox,never()).retry(anyLong(),anyString());
 }
 @Test void failedPublicationRemainsRetryable(){OutboxRepository outbox=mock(OutboxRepository.class);OrderService orders=mock(OrderService.class);QueryCache cache=mock(QueryCache.class);RabbitTemplate rabbit=mock(RabbitTemplate.class);when(outbox.pending(true)).thenReturn(Collections.singletonList(event("ORDER_TIMEOUT")));when(outbox.claim(1)).thenReturn(true);Map<String,Object> meta=new HashMap<>();meta.put("status","PENDING");when(orders.timeoutMetadata("order-1")).thenReturn(meta);when(orders.remainingMillis("order-1")).thenReturn(1000L);doThrow(new IllegalStateException("offline")).when(rabbit).convertAndSend(eq(""),eq(OrderMessaging.WAIT),eq("order-1"),any(MessagePostProcessor.class),any(CorrelationData.class));new BackendJobs(outbox,orders,cache,rabbit,true).dispatch();verify(outbox).retry(eq(1L),anyString());verify(outbox,never()).sent(1);}
 @Test void cacheInvalidationDispatchRunsWithoutRabbit(){OutboxRepository outbox=mock(OutboxRepository.class);OrderService orders=mock(OrderService.class);QueryCache cache=mock(QueryCache.class);RabbitTemplate rabbit=mock(RabbitTemplate.class);when(outbox.pending(false)).thenReturn(Collections.singletonList(event("CACHE_INVALIDATE")));when(outbox.claim(1)).thenReturn(true);when(cache.invalidate("catalog")).thenReturn(true);new BackendJobs(outbox,orders,cache,rabbit,false).dispatch();verify(outbox).sent(1);verifyNoInteractions(rabbit);}
 @Test void fallbackDelegatesDueOrdersToIdempotentClosure(){OutboxRepository outbox=mock(OutboxRepository.class);OrderService orders=mock(OrderService.class);when(orders.overdue()).thenReturn(Arrays.asList("one","two"));new BackendJobs(outbox,orders,mock(QueryCache.class),mock(RabbitTemplate.class),false).expire();verify(orders).expire("one");verify(orders).expire("two");}
}
