package com.lyh.collegenavigation.service;
import com.lyh.collegenavigation.common.DbRows;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
@Service
public class CartService {
 private final JdbcTemplate db;private final TransactionTemplate tx;
 public CartService(JdbcTemplate db,PlatformTransactionManager manager){this.db=db;this.tx=new TransactionTemplate(manager);}
 public List<Map<String,Object>> list(String owner){List<Map<String,Object>> rows=db.queryForList("SELECT c.id AS cart_id,g.id,g.sku,g.name,g.money,g.src,g.type,g.category,g.resource,g.active,c.quantity FROM shopcar c JOIN goods g ON g.id=c.product_id WHERE c.owner=? ORDER BY c.id",owner);rows.replaceAll(DbRows::lower);return rows;}
 public void add(String owner,int productId,int quantity){validate(quantity);tx.execute(status->{lockProduct(productId);Integer current=db.queryForObject("SELECT COUNT(*) FROM shopcar WHERE owner=? AND product_id=?",Integer.class,owner,productId);
  if(current!=null&&current>0){int n=db.update("UPDATE shopcar SET quantity=quantity+? WHERE owner=? AND product_id=? AND quantity+?<=999",quantity,owner,productId,quantity);if(n!=1)throw bad("购物车数量不能超过999");}
  else db.update("INSERT INTO shopcar(product_id,product_name,quantity,owner,type,time) SELECT id,name,?, ?,type,CURRENT_TIMESTAMP FROM goods WHERE id=?",quantity,owner,productId);
  return null;});}
 public void quantity(String owner,long cartId,int quantity){validate(quantity);if(db.update("UPDATE shopcar SET quantity=? WHERE id=? AND owner=?",quantity,cartId,owner)!=1)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"购物车记录不存在");}
 public void remove(String owner,long cartId){db.update("DELETE FROM shopcar WHERE id=? AND owner=?",cartId,owner);}
 public int resolveLegacy(String name,String type){List<Integer> ids=db.queryForList("SELECT id FROM goods WHERE name=? AND type=? AND active=1",Integer.class,name,type);if(ids.size()!=1)throw bad("商品名称不唯一或已下架，请按商品编号添加");return ids.get(0);}
 private void lockProduct(int id){List<Map<String,Object>> rows=db.queryForList("SELECT id FROM goods WHERE id=? AND active=1 FOR UPDATE",id);if(rows.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"商品不存在或已下架");}
 private void validate(int n){if(n<1||n>999)throw bad("数量应为1到999");}
 private static ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
}
