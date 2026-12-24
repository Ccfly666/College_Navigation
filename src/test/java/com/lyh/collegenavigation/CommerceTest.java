package com.lyh.collegenavigation;
import com.lyh.collegenavigation.config.*;
import com.lyh.collegenavigation.controller.*;
import com.lyh.collegenavigation.dto.*;
import com.lyh.collegenavigation.mapper.*;
import com.lyh.collegenavigation.mq.*;
import com.lyh.collegenavigation.security.*;
import com.lyh.collegenavigation.service.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.junit.jupiter.api.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
 "spring.datasource.url=jdbc:h2:mem:commerce_test;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=USER",
 "spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=",
 "spring.sql.init.mode=always","spring.sql.init.schema-locations=classpath:test-schema.sql",
 "backend.cache.enabled=false","backend.jobs.enabled=false","backend.rabbit.enabled=false"})
class CommerceTest {
 private static final String HASH=new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(4).encode("test");
 @org.springframework.boot.test.mock.mockito.SpyBean JdbcTemplate db;@Autowired OrderService orders;@Autowired CartService cart;@Autowired ProductAdminService products;@Autowired TestRestTemplate http;
 @BeforeEach void seed(){
  for(String table:Arrays.asList("wallet_transaction","shop_order_item","shop_order","backend_outbox","shopcar","goods","user"))db.update("DELETE FROM "+table);
  db.update("INSERT INTO user(username,password,identify,status) VALUES('buyer',?,'学生','正常'),('other',?,'学生','正常'),('manager',?,'管理员','正常')",HASH,HASH,HASH);
  db.update("UPDATE user SET money=1000.00");
  db.update("INSERT INTO goods(id,sku,name,money,resource,sold,src,type,category) VALUES(1,'sku1','课程一',19.90,5,0,'book1.png','课程','理学'),(2,'sku2','课程二',10.00,0,0,'book2.png','课程','理学')");
 }
 OrderRequest request(String key,int id,int quantity){OrderRequest q=new OrderRequest();q.requestKey=key;q.items=Collections.singletonList(new OrderRequest.Item(id,quantity));return q;}
 int stock(int id){return db.queryForObject("SELECT resource FROM goods WHERE id=?",Integer.class,id);}
 String number(Map<String,Object> order){return order.get("order_no").toString();}
 @Test void createSnapshotsPriceAndReservesStockAtomically(){Map<String,Object> order=orders.create("buyer",request("price_key_1",1,2));assertEquals("PENDING",order.get("status"));assertEquals("39.80",order.get("total_amount").toString());assertEquals(3,stock(1));assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM shop_order_item",Integer.class));assertTrue(db.queryForObject("SELECT COUNT(*) FROM backend_outbox WHERE event_type='ORDER_TIMEOUT'",Integer.class)>0);}
 @Test void insufficientSecondProductRollsBackWholeOrder(){OrderRequest q=request("rollback_1",1,2);q.items=Arrays.asList(new OrderRequest.Item(1,2),new OrderRequest.Item(2,1));assertThrows(Exception.class,()->orders.create("buyer",q));assertEquals(5,stock(1));assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM shop_order",Integer.class));assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM backend_outbox",Integer.class));}
 @Test void retriesAreIdempotentAndChangedPayloadIsRejected(){Map<String,Object> first=orders.create("buyer",request("same_key_1",1,1));Map<String,Object> retry=orders.create("buyer",request("same_key_1",1,1));assertEquals(number(first),number(retry));assertEquals(4,stock(1));assertThrows(Exception.class,()->orders.create("buyer",request("same_key_1",1,2)));}
 @Test void concurrentRequestsCannotOversell()throws Exception{ExecutorService pool=Executors.newFixedThreadPool(12);CountDownLatch start=new CountDownLatch(1);List<Future<Boolean>> work=new ArrayList<>();for(int i=0;i<20;i++){final int n=i;work.add(pool.submit(()->{start.await();try{orders.create("buyer",request("stock_key_"+n,1,1));return true;}catch(Exception e){return false;}}));}start.countDown();int successes=0;for(Future<Boolean> f:work)if(f.get(20,TimeUnit.SECONDS))successes++;pool.shutdownNow();assertEquals(5,successes);assertEquals(0,stock(1));assertEquals(5,db.queryForObject("SELECT COUNT(*) FROM shop_order WHERE status='PENDING'",Integer.class));}
 @Test void concurrentIdempotencyProducesOnlyOneOrder()throws Exception{ExecutorService pool=Executors.newFixedThreadPool(8);CountDownLatch start=new CountDownLatch(1);List<Future<String>> work=new ArrayList<>();for(int i=0;i<8;i++)work.add(pool.submit(()->{start.await();return number(orders.create("buyer",request("concurrent_same",1,1)));}));start.countDown();Set<String> ids=new HashSet<>();for(Future<String> f:work)ids.add(f.get(20,TimeUnit.SECONDS));pool.shutdownNow();assertEquals(1,ids.size());assertEquals(4,stock(1));}
 @Test void cancellationAndRepeatedTimeoutRestoreOnlyOnce(){String no=number(orders.create("buyer",request("cancel_key",1,2)));assertEquals("CANCELLED",orders.cancel("buyer",no).get("status"));orders.cancel("buyer",no);assertFalse(orders.expire(no));assertEquals(5,stock(1));}
 @Test void timeoutIsDueDateGuardedAndIdempotent(){String no=number(orders.create("buyer",request("timeout_key",1,2)));assertFalse(orders.expire(no));db.update("UPDATE shop_order SET expires_at=TIMESTAMP '2000-01-01 00:00:00' WHERE order_no=?",no);assertTrue(orders.expire(no));assertFalse(orders.expire(no));assertEquals(5,stock(1));assertEquals("EXPIRED",orders.detail("buyer",no).get("status"));}
 @Test void duplicatePaymentDoesNotDuplicateSales(){String no=number(orders.create("buyer",request("pay_key_1",1,2)));Map<String,Object> paid=orders.simulatePay("buyer",no);assertEquals("PAID",paid.get("status"));String reference=paid.get("payment_ref").toString();assertEquals(reference,orders.simulatePay("buyer",no).get("payment_ref"));assertEquals(2,db.queryForObject("SELECT sold FROM goods WHERE id=1",Integer.class));assertThrows(Exception.class,()->orders.cancel("buyer",no));assertFalse(orders.expire(no));assertEquals(3,stock(1));}
 @Test void expiredPaymentClosesAndRestoresInventory(){String no=number(orders.create("buyer",request("expired_pay",1,1)));db.update("UPDATE shop_order SET expires_at=TIMESTAMP '2000-01-01 00:00:00' WHERE order_no=?",no);assertEquals("EXPIRED",orders.simulatePay("buyer",no).get("status"));assertEquals(5,stock(1));}
 @Test void payAndCancelRaceKeepsInventoryConsistent()throws Exception{String no=number(orders.create("buyer",request("pay_cancel",1,1)));ExecutorService pool=Executors.newFixedThreadPool(2);CountDownLatch start=new CountDownLatch(1);Future<?> a=pool.submit(()->{try{start.await();orders.simulatePay("buyer",no);}catch(Exception ignored){}});Future<?> b=pool.submit(()->{try{start.await();orders.cancel("buyer",no);}catch(Exception ignored){}});start.countDown();a.get(10,TimeUnit.SECONDS);b.get(10,TimeUnit.SECONDS);pool.shutdownNow();String status=orders.detail("buyer",no).get("status").toString();assertTrue(status.equals("PAID")||status.equals("CANCELLED"));assertEquals(status.equals("PAID")?4:5,stock(1));}
 @Test void orderAndCartOwnershipCannotBeForged(){String no=number(orders.create("buyer",request("owner_key",1,1)));assertThrows(Exception.class,()->orders.detail("other",no));assertThrows(Exception.class,()->orders.cancel("other",no));cart.add("buyer",1,1);long id=((Number)cart.list("buyer").get(0).get("cart_id")).longValue();assertThrows(Exception.class,()->cart.quantity("other",id,5));cart.remove("other",id);assertEquals(1,cart.list("buyer").size());}
 @Test void cartMergesPersistsAndCheckoutConsumesSelectedRows(){cart.add("buyer",1,1);cart.add("buyer",1,1);assertEquals(1,cart.list("buyer").size());long id=((Number)cart.list("buyer").get(0).get("cart_id")).longValue();assertEquals(2,((Number)cart.list("buyer").get(0).get("quantity")).intValue());OrderRequest q=new OrderRequest();q.requestKey="cart_checkout";q.cartIds=Collections.singletonList(id);Map<String,Object> order=orders.create("buyer",q);assertEquals(3,stock(1));assertTrue(cart.list("buyer").isEmpty());assertEquals(number(order),number(orders.create("buyer",q)));}
 @Test void priceSnapshotsRemainAfterCatalogPriceChange(){String no=number(orders.create("buyer",request("snapshot_key",1,1)));db.update("UPDATE goods SET money=999 WHERE id=1");assertEquals("19.90",orders.detail("buyer",no).get("total_amount").toString());}
 @Test void softDeletePreservesOrderHistoryAndBlocksNewSales(){String no=number(orders.create("buyer",request("delete_key",1,1)));products.remove(Collections.singletonList(1));assertThrows(Exception.class,()->orders.create("other",request("deleted_item",1,1)));assertNotNull(orders.detail("buyer",no).get("items"));orders.cancel("buyer",no);assertEquals(5,stock(1));}
 @Test void catalogOptimisticVersionRejectsStaleStockEdit(){Map<String,Object> input=new HashMap<>();input.put("id",1);input.put("version",0);input.put("goodsname","课程一");input.put("money","19.90");input.put("resource",8);input.put("type","课程");input.put("category","理学");assertEquals(1,products.update(input));assertThrows(Exception.class,()->products.update(input));assertEquals(8,stock(1));}
 @Test void unauthenticatedAndNonAdminRequestsAreRejected(){assertEquals(401,http.getForEntity("/api/cart",String.class).getStatusCodeValue());assertEquals(401,http.postForEntity("/admin_getgoods",new HashMap<>(),String.class).getStatusCodeValue());Map<String,String> login=new HashMap<>();login.put("username","buyer");login.put("password","test");ResponseEntity<String> r=http.postForEntity("/identify",login,String.class);HttpHeaders h=new HttpHeaders();h.add("Cookie",r.getHeaders().getFirst("Set-Cookie"));assertEquals(403,http.postForEntity("/admin_getgoods",new HttpEntity<>(new HashMap<>(),h),String.class).getStatusCodeValue());}
 @Test void malformedCartIdentifiersAreRejectedBeforeSorting(){OrderRequest q=new OrderRequest();q.requestKey="invalid_cart";q.cartIds=Arrays.asList(null,1L);assertThrows(org.springframework.web.server.ResponseStatusException.class,()->orders.create("buyer",q));assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM shop_order",Integer.class));}
 @Test void sixItemCheckoutReadsCartOnceAndRetainsRetrySnapshots(){
  db.update("UPDATE goods SET resource=5 WHERE id=2");
  for(int id=3;id<=6;id++)db.update("INSERT INTO goods(id,sku,name,money,resource,sold,type,category) VALUES(?,?,?,10,5,0,'课程','理学')",id,"batch"+id,"批量商品"+id);
  for(int id=1;id<=6;id++)cart.add("buyer",id,1);
  OrderRequest q=new OrderRequest();q.requestKey="six_cart_batch";q.cartIds=db.queryForList("SELECT id FROM shopcar WHERE owner='buyer' ORDER BY id",Long.class);
  org.mockito.Mockito.clearInvocations(db);
  String no=number(orders.create("buyer",q));
  long reads=org.mockito.Mockito.mockingDetails(db).getInvocations().stream().filter(i->i.getMethod().getName().equals("queryForList")&&i.getArguments().length>0&&i.getArguments()[0].toString().contains("FROM shopcar")).count();
  assertEquals(1,reads,"Checkout must not read each cart row separately");
  assertEquals(6,db.queryForObject("SELECT COUNT(*) FROM shop_order_item",Integer.class));
  assertTrue(cart.list("buyer").isEmpty());for(int id=1;id<=6;id++)assertEquals(4,stock(id));
  assertEquals(no,number(orders.create("buyer",q)));assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM shop_order",Integer.class));
 }
 @Test void mixedOwnerBatchFailsWithoutConsumingAnyStockOrCart(){
  cart.add("buyer",1,1);cart.add("other",1,1);
  OrderRequest q=new OrderRequest();q.requestKey="mixed_cart_batch";q.cartIds=db.queryForList("SELECT id FROM shopcar ORDER BY id",Long.class);
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->orders.create("buyer",q));
  assertEquals(5,stock(1));assertEquals(2,db.queryForObject("SELECT COUNT(*) FROM shopcar",Integer.class));
  assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM shop_order",Integer.class));
 }

}
