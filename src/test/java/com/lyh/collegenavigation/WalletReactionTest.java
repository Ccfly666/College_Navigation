package com.lyh.collegenavigation;
import com.lyh.collegenavigation.config.*;
import com.lyh.collegenavigation.controller.*;
import com.lyh.collegenavigation.dto.*;
import com.lyh.collegenavigation.mapper.*;
import com.lyh.collegenavigation.mq.*;
import com.lyh.collegenavigation.security.*;
import com.lyh.collegenavigation.service.*;
import com.lyh.collegenavigation.service.CommentReactionService;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.junit.jupiter.api.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
 "spring.datasource.url=jdbc:h2:mem:wallet_reaction;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=USER",
 "spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=",
 "spring.sql.init.mode=always","spring.sql.init.schema-locations=classpath:test-schema.sql",
 "backend.cache.enabled=false","backend.jobs.enabled=false","backend.rabbit.enabled=false"})
class WalletReactionTest {
 @Autowired JdbcTemplate db;@Autowired OrderService orders;@SpyBean WalletService wallet;
 @Autowired CommentReactionService reactions;@Autowired TestRestTemplate http;
 @BeforeEach void seed(){reset(wallet);for(String table:Arrays.asList("comment_reaction","user_comment","wallet_transaction","shop_order_item","shop_order","backend_outbox","shopcar","goods","user"))db.update("DELETE FROM "+table);
  db.update("INSERT INTO user(username,password,identify,status,money) VALUES('a','test','学生','正常',100.00),('b','test','学生','正常',20.00)");
  db.update("INSERT INTO goods(id,sku,name,money,resource,sold,type,category) VALUES(1,'wallet-sku','测试书',60.00,10,0,'书籍','理学')");
  db.update("INSERT INTO user_comment(id,username,comment,good,bad,major) VALUES(1,'a','旧评论',28,3,'计算机')");
 }
 BigDecimal balance(){return db.queryForObject("SELECT money FROM user WHERE username='a'",BigDecimal.class);}
 String order(String key){OrderRequest r=new OrderRequest();r.requestKey=key;r.items=Collections.singletonList(new OrderRequest.Item(1,1));return orders.create("a",r).get("order_no").toString();}
 void parallel(int n,Runnable work)throws Exception{ExecutorService pool=Executors.newFixedThreadPool(Math.min(n,8));try{List<Future<?>> futures=new ArrayList<>();for(int i=0;i<n;i++)futures.add(pool.submit(work));for(Future<?> f:futures)f.get(15,TimeUnit.SECONDS);}finally{pool.shutdownNow();}}
 @Test void rechargeUsesExactDecimalsAndRetryKey(){wallet.recharge("a",new BigDecimal("0.10"),"recharge_1");wallet.recharge("a",new BigDecimal("0.1"),"recharge_1");assertEquals(new BigDecimal("100.10"),balance());assertThrows(Exception.class,()->wallet.recharge("a",new BigDecimal("0.20"),"recharge_1"));assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM wallet_transaction",Integer.class));}
 @Test void illegalAmountsRejected(){for(String value:Arrays.asList("0","-1","1.001","10000.01","1E+50"))assertThrows(Exception.class,()->wallet.recharge("a",new BigDecimal(value),"invalid_1"));assertThrows(Exception.class,()->wallet.recharge("a",null,"invalid_1"));assertEquals(new BigDecimal("100.00"),balance());}
 @Test void freeCatalogItemPaysWithoutDebitOrZeroLedger(){db.update("UPDATE goods SET money=0 WHERE id=1");String no=order("free_order");assertEquals("PAID",orders.simulatePay("a",no).get("status"));assertEquals(new BigDecimal("100.00"),balance());assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM wallet_transaction",Integer.class));}
 @Test void concurrentRechargeRetryCreditsOnce()throws Exception{parallel(12,()->wallet.recharge("a",new BigDecimal("12.34"),"concurrent_key"));assertEquals(new BigDecimal("112.34"),balance());assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM wallet_transaction",Integer.class));}
 @Test void duplicatePaymentDebitsOnce()throws Exception{String no=order("duplicate_pay");parallel(10,()->orders.simulatePay("a",no));assertEquals(new BigDecimal("40.00"),balance());assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM wallet_transaction WHERE transaction_type='ORDER_PAYMENT'",Integer.class));assertEquals("PAID",orders.detail("a",no).get("status"));}
 @Test void differentOrdersCannotOverdraw()throws Exception{String first=order("first_order"),second=order("second_order");ExecutorService pool=Executors.newFixedThreadPool(2);try{List<Future<?>> tasks=new ArrayList<>();for(String no:Arrays.asList(first,second))tasks.add(pool.submit(()->{try{orders.simulatePay("a",no);}catch(org.springframework.web.server.ResponseStatusException e){assertEquals(409,e.getRawStatusCode());}}));for(Future<?> f:tasks)f.get(10,TimeUnit.SECONDS);}finally{pool.shutdownNow();}assertEquals(new BigDecimal("40.00"),balance());assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM shop_order WHERE status='PAID'",Integer.class));}
 @Test void wrongOwnerAndClosedOrdersNeverDebit(){String no=order("closed_order");assertThrows(Exception.class,()->orders.simulatePay("b",no));orders.cancel("a",no);assertThrows(Exception.class,()->orders.simulatePay("a",no));assertEquals(new BigDecimal("100.00"),balance());assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM wallet_transaction",Integer.class));}
 @Test void paymentAndTimeoutRaceHasOneOutcome()throws Exception{String no=order("timeout_order");db.update("UPDATE shop_order SET expires_at=TIMESTAMP '2000-01-01 00:00:00' WHERE order_no=?",no);parallel(10,()->{try{orders.simulatePay("a",no);}catch(org.springframework.web.server.ResponseStatusException e){assertEquals(409,e.getRawStatusCode());}orders.expire(no);});assertEquals("EXPIRED",orders.detail("a",no).get("status"));assertEquals(new BigDecimal("100.00"),balance());assertEquals(10,db.queryForObject("SELECT resource FROM goods WHERE id=1",Integer.class));}
 @Test void failureAfterDebitRollsBackBalanceLedgerAndOrder(){String no=order("rollback_pay");doAnswer(invocation->{invocation.callRealMethod();throw new IllegalStateException("injected after ledger");}).when(wallet).payLocked(eq("a"),eq(no),any(BigDecimal.class));assertThrows(Exception.class,()->orders.simulatePay("a",no));assertEquals(new BigDecimal("100.00"),balance());assertEquals("PENDING",orders.detail("a",no).get("status"));assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM wallet_transaction",Integer.class));assertEquals(0,db.queryForObject("SELECT sold FROM goods WHERE id=1",Integer.class));}
 @Test void reactionsToggleSwitchAndKeepHistoricalCounts(){assertEquals(29,reactions.set("a",1,1).getGood());assertEquals(29,reactions.set("a",1,1).getGood());assertEquals(28,reactions.set("a",1,-1).getGood());assertEquals(4,reactions.set("a",1,-1).getBad());assertEquals(0,reactions.set("a",1,0).getReaction());assertEquals(3,reactions.set("a",1,0).getBad());reactions.set("a",1,1);assertEquals(30,reactions.set("b",1,1).getGood());assertEquals(2,db.queryForObject("SELECT COUNT(*) FROM comment_reaction",Integer.class));}
 @Test void concurrentReactionIsUniqueAndDeleteCascades()throws Exception{parallel(12,()->reactions.set("a",1,1));assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM comment_reaction",Integer.class));assertEquals(29,reactions.set("a",1,1).getGood());db.update("DELETE FROM user_comment WHERE id=1");assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM comment_reaction",Integer.class));}
 @Test void invalidOrMissingCommentRejected(){assertThrows(Exception.class,()->reactions.set("a",2,1));assertThrows(Exception.class,()->reactions.set("a",1,2));assertThrows(Exception.class,()->reactions.set("a",1,null));}
 @Test void walletAndReactionRequireAuthentication(){assertEquals(401,http.getForEntity("/api/wallet",String.class).getStatusCodeValue());assertEquals(401,http.postForEntity("/api/wallet/recharge",Collections.singletonMap("amount",10),String.class).getStatusCodeValue());org.springframework.http.ResponseEntity<String> reply=http.exchange("/api/comments/1/reaction",org.springframework.http.HttpMethod.PUT,new org.springframework.http.HttpEntity<>(Collections.singletonMap("state",1)),String.class);assertEquals(401,reply.getStatusCodeValue());}
}
