package com.lyh.collegenavigation.service;
import com.lyh.collegenavigation.dto.OrderRequest;
import com.lyh.collegenavigation.mapper.OutboxRepository;
import com.lyh.collegenavigation.common.DbRows;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.sql.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
@Service
public class OrderService {
 private final JdbcTemplate db;private final TransactionTemplate tx;private final OutboxRepository outbox;private final CacheInvalidation cache;private final int timeout;private final WalletService wallet;
 public OrderService(JdbcTemplate db,PlatformTransactionManager manager,OutboxRepository outbox,CacheInvalidation cache,WalletService wallet,@Value("${backend.order.timeout-seconds:900}")int timeout){this.db=db;this.tx=new TransactionTemplate(manager);this.outbox=outbox;this.cache=cache;this.timeout=Math.max(1,timeout);this.wallet=wallet;}
 public Map<String,Object> create(String owner,OrderRequest request){
  if(request==null||request.requestKey==null||!request.requestKey.matches("[A-Za-z0-9_-]{8,80}"))throw bad("请提供8到80位幂等请求编号");
  boolean cart=request.cartIds!=null&&!request.cartIds.isEmpty();
  if(cart&&request.items!=null&&!request.items.isEmpty())throw bad("商品清单和购物车清单只能选择一种");
  TreeMap<Integer,Integer> direct=cart?null:normalize(request.items);
  if(cart&&(request.cartIds.size()>50||request.cartIds.stream().anyMatch(id->id==null||id<1)))throw bad("购物车条目无效");
  List<Long> cartIds=cart?new ArrayList<>(new TreeSet<>(request.cartIds)):Collections.emptyList();
  if(cart&&(cartIds.size()>50||cartIds.stream().anyMatch(id->id==null||id<1)))throw bad("购物车条目无效");
  String hash=hash(cart?"cart:"+cartIds.toString():"items:"+direct.toString());
  Map<String,Object> existing=findByRequest(owner,request.requestKey);if(existing!=null)return verifyExisting(existing,hash,owner);
  try{return tx.execute(status->{
   // Insert the unique idempotency key first. Concurrent retries serialize on this unique constraint.
   String number=UUID.randomUUID().toString();LocalDateTime now=outbox.now();KeyHolder holder=new GeneratedKeyHolder();
   db.update(c->{PreparedStatement p=c.prepareStatement("INSERT INTO shop_order(order_no,owner,request_key,payload_hash,status,total_amount,created_at,expires_at) VALUES(?,?,?,?,'PENDING',0,?,?)",new String[]{"id"});p.setString(1,number);p.setString(2,owner);p.setString(3,request.requestKey);p.setString(4,hash);p.setTimestamp(5,Timestamp.valueOf(now));p.setTimestamp(6,Timestamp.valueOf(now.plusSeconds(timeout)));return p;},holder);
   long id=holder.getKey().longValue();Map<Long,Integer> cartQuantities=new HashMap<>();TreeMap<Integer,Integer> items=cart?cartItems(owner,cartIds,cartQuantities):direct;BigDecimal total=BigDecimal.ZERO;
   // Ascending product IDs give all multi-item orders the same row-lock order.
   for(Map.Entry<Integer,Integer> item:items.entrySet()){
    List<Map<String,Object>> products=db.queryForList("SELECT id,sku,name,money,resource,active FROM goods WHERE id=? FOR UPDATE",item.getKey());
    if(products.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"商品不存在");
    Map<String,Object> product=DbRows.lower(products.get(0));int count=item.getValue();
    BigDecimal price=new BigDecimal(product.get("money").toString());BigDecimal amount=price.multiply(BigDecimal.valueOf(count));
    int changed=db.update("UPDATE goods SET resource=resource-?,version=version+1 WHERE id=? AND active=1 AND resource>=?",count,item.getKey(),count);
    if(changed!=1)throw new ResponseStatusException(HttpStatus.CONFLICT,"商品已下架或库存不足");
    db.update("INSERT INTO shop_order_item(order_id,product_id,product_name,sku,unit_price,quantity,line_amount) VALUES(?,?,?,?,?,?,?)",id,item.getKey(),product.get("name"),product.get("sku"),price,count,amount);total=total.add(amount);
   }
   db.update("UPDATE shop_order SET total_amount=? WHERE id=?",total,id);
   if(cart)for(Long cartId:cartIds)if(db.update("DELETE FROM shopcar WHERE id=? AND owner=? AND quantity=?",cartId,owner,cartQuantities.get(cartId))!=1)throw new ResponseStatusException(HttpStatus.CONFLICT,"购物车已变化，请刷新后重试");
   outbox.record("ORDER_TIMEOUT",number,number);cache.record("catalog");return detail(owner,number);
  });}catch(DuplicateKeyException e){Map<String,Object> found=findByRequest(owner,request.requestKey);if(found!=null)return verifyExisting(found,hash,owner);throw e;}
 }
 public Map<String,Object> detail(String owner,String number){Map<String,Object> order=one("SELECT * FROM shop_order WHERE owner=? AND order_no=?",owner,number);if(order==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"订单不存在");order.put("items",rows("SELECT product_id,product_name,sku,unit_price,quantity,line_amount FROM shop_order_item WHERE order_id=? ORDER BY product_id",order.get("id")));return order;}
 public Map<String,Object> list(String owner,int page,int size){size=Math.min(100,Math.max(1,size));page=Math.max(1,page);Long total=db.queryForObject("SELECT COUNT(*) FROM shop_order WHERE owner=?",Long.class,owner);Map<String,Object> result=new LinkedHashMap<>();result.put("records",rows("SELECT order_no,status,total_amount,created_at,expires_at,paid_at,closed_at FROM shop_order WHERE owner=? ORDER BY id DESC LIMIT ? OFFSET ?",owner,size,(long)(page-1)*size));result.put("total",total);result.put("pageNum",page);result.put("pageSize",size);result.put("pages",total==null?0:(total+size-1)/size);return result;}
 public Map<String,Object> cancel(String owner,String number){return tx.execute(status->{Map<String,Object> order=lock(number);if(order==null||!owner.equals(order.get("owner")))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"订单不存在");String state=order.get("status").toString();if(state.equals("PAID"))throw new ResponseStatusException(HttpStatus.CONFLICT,"已支付订单不能直接取消");if(state.equals("PENDING"))closeLocked(order,"CANCELLED","USER_CANCEL");return detail(owner,number);});}
 public Map<String,Object> simulatePay(String owner,String number){return tx.execute(status->{Map<String,Object> order=lock(number);if(order==null||!owner.equals(order.get("owner")))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"订单不存在");String state=order.get("status").toString();
  if(state.equals("PAID"))return detail(owner,number);
  if(!state.equals("PENDING"))throw new ResponseStatusException(HttpStatus.CONFLICT,"订单已关闭");
  if(!expires(order).isAfter(outbox.now())){closeLocked(order,"EXPIRED","PAY_AFTER_TIMEOUT");return detail(owner,number);}
  int changed=db.update("UPDATE shop_order SET status='PAID',paid_at=CURRENT_TIMESTAMP,payment_ref=? WHERE id=? AND status='PENDING' AND expires_at>CURRENT_TIMESTAMP","WALLET-"+UUID.randomUUID(),order.get("id"));
  if(changed!=1){closeLocked(order,"EXPIRED","PAY_AFTER_TIMEOUT");return detail(owner,number);}
  wallet.payLocked(owner,number,(BigDecimal)order.get("total_amount"));
  for(Map<String,Object> item:rows("SELECT product_id,quantity FROM shop_order_item WHERE order_id=? ORDER BY product_id",order.get("id")))db.update("UPDATE goods SET sold=sold+?,version=version+1 WHERE id=?",item.get("quantity"),item.get("product_id"));
  db.update("UPDATE backend_outbox SET status='SENT',sent_at=CURRENT_TIMESTAMP WHERE event_type='ORDER_TIMEOUT' AND aggregate_key=? AND status='NEW'",number);cache.record("catalog");return detail(owner,number);
 });}
 public boolean expire(String number){return Boolean.TRUE.equals(tx.execute(status->{Map<String,Object> order=lock(number);if(order==null||!"PENDING".equals(order.get("status"))||expires(order).isAfter(outbox.now()))return false;closeLocked(order,"EXPIRED","PAYMENT_TIMEOUT");return true;}));}
 public long remainingMillis(String number){Map<String,Object> order=timeoutMetadata(number);return order==null?1:java.time.Duration.between(outbox.now(),expires(order)).toMillis();}
 public Map<String,Object> timeoutMetadata(String number){return one("SELECT status,expires_at FROM shop_order WHERE order_no=?",number);}
 public List<String> overdue(){return db.queryForList("SELECT order_no FROM shop_order WHERE status='PENDING' AND expires_at<=CURRENT_TIMESTAMP ORDER BY id LIMIT 100",String.class);}
 private void closeLocked(Map<String,Object> order,String state,String reason){int updated=db.update("UPDATE shop_order SET status=?,closed_at=CURRENT_TIMESTAMP,close_reason=? WHERE id=? AND status='PENDING'",state,reason,order.get("id"));if(updated!=1)return;
  db.update("UPDATE backend_outbox SET status='SENT',sent_at=CURRENT_TIMESTAMP WHERE event_type='ORDER_TIMEOUT' AND aggregate_key=? AND status='NEW'",order.get("order_no"));
  for(Map<String,Object> item:rows("SELECT product_id,quantity FROM shop_order_item WHERE order_id=? ORDER BY product_id",order.get("id")))db.update("UPDATE goods SET resource=resource+?,version=version+1 WHERE id=?",item.get("quantity"),item.get("product_id"));cache.record("catalog");
 }
 private TreeMap<Integer,Integer> cartItems(String owner,List<Long> ids,Map<Long,Integer> snapshot){
  String marks=String.join(",",Collections.nCopies(ids.size(),"?"));
  List<Object> args=new ArrayList<>();args.add(owner);args.addAll(ids);
  List<Map<String,Object>> selected=rows("SELECT id,product_id,quantity FROM shopcar WHERE owner=? AND id IN ("+marks+") ORDER BY id",args.toArray());
  if(selected.size()!=ids.size())throw bad("购物车已变化，请刷新后重试");
  TreeMap<Integer,Integer> result=new TreeMap<>();
  for(Map<String,Object> row:selected){Long id=((Number)row.get("id")).longValue();int quantity=((Number)row.get("quantity")).intValue();snapshot.put(id,quantity);result.merge(((Number)row.get("product_id")).intValue(),quantity,Integer::sum);}
  checkItems(result);return result;
 }
 private TreeMap<Integer,Integer> normalize(List<OrderRequest.Item> items){if(items==null||items.isEmpty()||items.size()>50)throw bad("商品清单应为1至50项");TreeMap<Integer,Integer> result=new TreeMap<>();for(OrderRequest.Item item:items){if(item==null||item.productId<1||item.quantity<1||item.quantity>999)throw bad("商品或数量无效");result.merge(item.productId,item.quantity,Integer::sum);}checkItems(result);return result;}
 private void checkItems(TreeMap<Integer,Integer> items){if(items.isEmpty()||items.size()>50||items.values().stream().anyMatch(n->n<1||n>999))throw bad("订单商品数量无效");}
 private Map<String,Object> lock(String number){return one("SELECT * FROM shop_order WHERE order_no=? FOR UPDATE",number);}
 private Map<String,Object> findByRequest(String owner,String key){return one("SELECT * FROM shop_order WHERE owner=? AND request_key=?",owner,key);}
 private Map<String,Object> verifyExisting(Map<String,Object> order,String hash,String owner){if(!hash.equals(order.get("payload_hash")))throw new ResponseStatusException(HttpStatus.CONFLICT,"同一幂等编号不能提交不同的商品清单");return detail(owner,order.get("order_no").toString());}
 private LocalDateTime expires(Map<String,Object> row){Object value=row.get("expires_at");return value instanceof Timestamp?((Timestamp)value).toLocalDateTime():(LocalDateTime)value;}
 private Map<String,Object> one(String sql,Object...args){List<Map<String,Object>> rows=rows(sql,args);return rows.isEmpty()?null:rows.get(0);}
 private List<Map<String,Object>> rows(String sql,Object...args){List<Map<String,Object>> rows=db.queryForList(sql,args);rows.replaceAll(DbRows::lower);return rows;}
 private static String hash(String value){try{StringBuilder s=new StringBuilder();for(byte b:MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)))s.append(String.format("%02x",b&255));return s.toString();}catch(Exception e){throw new IllegalStateException(e);}}
 private static ResponseStatusException bad(String message){return new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}
}
