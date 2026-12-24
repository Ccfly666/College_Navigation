package com.lyh.collegenavigation;
import com.lyh.collegenavigation.common.DbRows;
import com.lyh.collegenavigation.config.*;
import com.lyh.collegenavigation.controller.*;
import com.lyh.collegenavigation.dto.*;
import com.lyh.collegenavigation.mapper.*;
import com.lyh.collegenavigation.mq.*;
import com.lyh.collegenavigation.security.*;
import com.lyh.collegenavigation.service.*;
import com.lyh.collegenavigation.cache.QueryCache;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.core.*;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import java.util.*;
import java.util.function.BooleanSupplier;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
/** Requires a real, isolated local broker on 5673. No mock publication or scheduled DB expiry. */
@EnabledIfEnvironmentVariable(named="COLLEGE_RABBIT_TEST",matches="true")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
 "spring.datasource.url=jdbc:h2:mem:rabbit_test;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=USER",
 "spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=",
 "backend.cache.enabled=false","backend.jobs.enabled=false","backend.jobs.expire.enabled=false","backend.rabbit.enabled=true",
 "backend.order.timeout-seconds=6","spring.rabbitmq.host=127.0.0.1","spring.rabbitmq.port=5673","spring.rabbitmq.username=guest","spring.rabbitmq.password=guest",
 "spring.rabbitmq.listener.simple.auto-startup=false",
 "spring.sql.init.mode=always","spring.sql.init.schema-locations=classpath:test-schema.sql"
})
class RabbitLiveTest {
 @Autowired JdbcTemplate db;@Autowired OrderService orders;@Autowired OutboxRepository outbox;@Autowired QueryCache cache;
 @Autowired RabbitTemplate rabbit;@Autowired RabbitAdmin admin;@Autowired RabbitListenerEndpointRegistry listeners;
 @SpyBean OrderMessaging.Listener listener;
 @BeforeEach void seed(){listeners.stop();admin.initialize();admin.purgeQueue(OrderMessaging.WAIT,false);admin.purgeQueue(OrderMessaging.CLOSE,false);for(String table:Arrays.asList("wallet_transaction","shop_order_item","shop_order","backend_outbox","shopcar","goods","user"))db.update("DELETE FROM "+table);db.update("INSERT INTO user(username,password,identify,status) VALUES('buyer','not-login-fixture','学生','正常')");db.update("UPDATE user SET money=1000.00 WHERE username='buyer'");db.update("INSERT INTO goods(id,name,money,resource,sold,type,category) VALUES(1,'MQ验收商品',10,20,0,'课程','理学')");}
 @AfterEach void stop(){listeners.stop();admin.purgeQueue(OrderMessaging.WAIT,false);admin.purgeQueue(OrderMessaging.CLOSE,false);}
 String create(String key){OrderRequest r=new OrderRequest();r.requestKey=key;r.items=Collections.singletonList(new OrderRequest.Item(1,2));return orders.create("buyer",r).get("order_no").toString();}
 String status(String no){return db.queryForObject("SELECT status FROM shop_order WHERE order_no=?",String.class,no);}
 int stock(){return db.queryForObject("SELECT resource FROM goods WHERE id=1",Integer.class);}
 void await(BooleanSupplier condition)throws Exception {long end=System.currentTimeMillis()+15000;while(!condition.getAsBoolean()&&System.currentTimeMillis()<end)Thread.sleep(100);assertTrue(condition.getAsBoolean());}
 @Test void ttlDeadLetterConsumerAndDuplicatePaidCancelledMessages()throws Exception {
  String no=create("rabbit_live_timeout");new BackendJobs(outbox,orders,cache,rabbit,true).dispatch();
  assertEquals("SENT",db.queryForObject("SELECT status FROM backend_outbox WHERE event_type='ORDER_TIMEOUT' AND aggregate_key=?",String.class,no));
  // No listener or scanner is running. Receive from DLQ and verify RabbitMQ's x-death metadata.
  Message dead=rabbit.receive(OrderMessaging.CLOSE,12000);assertNotNull(dead);
  List<?> death=(List<?>)dead.getMessageProperties().getHeaders().get("x-death");assertNotNull(death);Map<?,?> first=(Map<?,?>)death.get(0);
  assertEquals("expired",first.get("reason").toString());assertEquals(OrderMessaging.WAIT,first.get("queue").toString());assertEquals("PENDING",status(no));assertEquals(18,stock());
  rabbit.send(OrderMessaging.CLOSE,dead);listeners.start();await(()->"EXPIRED".equals(status(no)));assertEquals(20,stock());
  rabbit.convertAndSend(OrderMessaging.CLOSE,no);verify(listener,timeout(5000).times(2)).timeout(no);assertEquals(20,stock());
  String paid=create("rabbit_live_paid"),cancelled=create("rabbit_live_cancel");orders.simulatePay("buyer",paid);orders.cancel("buyer",cancelled);
  rabbit.convertAndSend(OrderMessaging.CLOSE,paid);rabbit.convertAndSend(OrderMessaging.CLOSE,cancelled);
  verify(listener,timeout(5000)).timeout(paid);verify(listener,timeout(5000)).timeout(cancelled);
  assertEquals("PAID",status(paid));assertEquals("CANCELLED",status(cancelled));assertEquals(18,stock());
  System.out.println("RABBIT_LIVE: publisher ACK; x-death=expired; DB=PENDING before consumer; EXPIRED/restock after consumer; duplicate/paid/cancelled safe; automatic jobs disabled");
 }
 @Test void unreachableBrokerLeavesOutboxRetryAndDatabaseFallbackClosesOrder()throws Exception {
  String no=create("rabbit_live_outage");CachingConnectionFactory unreachable=new CachingConnectionFactory("127.0.0.1",5674);unreachable.setConnectionTimeout(500);
  try {
   BackendJobs jobs=new BackendJobs(outbox,orders,cache,new RabbitTemplate(unreachable),true);jobs.dispatch();
   assertEquals("NEW",db.queryForObject("SELECT status FROM backend_outbox WHERE event_type='ORDER_TIMEOUT' AND aggregate_key=?",String.class,no));
   assertTrue(db.queryForObject("SELECT attempts FROM backend_outbox WHERE event_type='ORDER_TIMEOUT' AND aggregate_key=?",Integer.class,no)>=1);
   assertNotNull(db.queryForObject("SELECT last_error FROM backend_outbox WHERE event_type='ORDER_TIMEOUT' AND aggregate_key=?",String.class,no));
   // The due time suppresses immediate retry; make it due and recover against the real broker.
   assertTrue(outbox.pending(true).stream().noneMatch(e->no.equals(com.lyh.collegenavigation.common.DbRows.lower(e).get("aggregate_key"))));
   db.update("UPDATE backend_outbox SET next_attempt_at=TIMESTAMP '2000-01-01 00:00:00' WHERE aggregate_key=?",no);
   new BackendJobs(outbox,orders,cache,rabbit,true).dispatch();
   assertEquals("SENT",db.queryForObject("SELECT status FROM backend_outbox WHERE event_type='ORDER_TIMEOUT' AND aggregate_key=?",String.class,no));
   assertEquals(2,db.queryForObject("SELECT attempts FROM backend_outbox WHERE event_type='ORDER_TIMEOUT' AND aggregate_key=?",Integer.class,no));
   listeners.start();await(()->"EXPIRED".equals(status(no)));assertEquals(20,stock());listeners.stop();
   String fallback=create("rabbit_live_fallback");jobs.dispatch();
   db.update("UPDATE shop_order SET expires_at=TIMESTAMP '2000-01-01 00:00:00' WHERE order_no=?",fallback);
   // Manually exercise the real fallback method; only this outage case permits DB scanning.
   jobs.expire();assertEquals("EXPIRED",status(fallback));assertEquals(20,stock());
   assertEquals("SENT",db.queryForObject("SELECT status FROM backend_outbox WHERE event_type='ORDER_TIMEOUT' AND aggregate_key=?",String.class,fallback));
   System.out.println("RABBIT_OUTAGE: real connection refusal at 5674 -> outbox retry retained -> real broker recovery ACK/consumer expiry -> second outage DB fallback/restock");
  }finally{unreachable.destroy();}
 }
}
