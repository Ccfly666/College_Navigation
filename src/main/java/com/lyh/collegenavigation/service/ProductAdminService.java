package com.lyh.collegenavigation.service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.math.*;
import java.util.*;
@Service
public class ProductAdminService {
 private final JdbcTemplate db;private final TransactionTemplate tx;private final CacheInvalidation cache;
 public ProductAdminService(JdbcTemplate db,PlatformTransactionManager manager,CacheInvalidation cache){this.db=db;this.tx=new TransactionTemplate(manager);this.cache=cache;}
 public int create(Map<String,Object> input){String name=text(input,"goodsname",100),type=text(input,"type",30),category=text(input,"category",32),src=text(input,"src",160);checkType(type);BigDecimal money=price(input.containsKey("price")?input.get("price"):input.get("money"));int stock=stock(input.get("resource"));return tx.execute(s->{int n=db.update("INSERT INTO goods(sku,name,money,resource,sold,src,type,category,active,version) VALUES(?,?,?,?,0,?,?,?,1,0)",UUID.randomUUID().toString(),name,money,stock,src,type,category);cache.record("catalog");return n;});}
 public int update(Map<String,Object> input){String name=text(input,"goodsname",100),type=text(input,"type",30),category=text(input,"category",32);checkType(type);BigDecimal money=price(input.get("money"));int stock=stock(input.get("resource"));int id=integer(input.get("id")),version=integer(input.get("version"));return tx.execute(s->{int n=db.update("UPDATE goods SET name=?,money=?,resource=?,type=?,category=?,version=version+1 WHERE id=? AND version=? AND active=1",name,money,stock,type,category,id,version);if(n!=1)throw new ResponseStatusException(HttpStatus.CONFLICT,"商品已变化，请刷新后再编辑");cache.record("catalog");return n;});}
 public int remove(Collection<Integer> ids){if(ids==null||ids.isEmpty()||ids.size()>100)throw bad("请选择1至100件商品");return tx.execute(s->{int n=0;for(Integer id:new TreeSet<>(ids))n+=db.update("UPDATE goods SET active=0,version=version+1 WHERE id=? AND active=1",id);cache.record("catalog");return n;});}
 public int resolve(String name){List<Integer> ids=db.queryForList("SELECT id FROM goods WHERE name=? AND active=1",Integer.class,name);if(ids.size()!=1)throw bad("名称不唯一，请按商品编号操作");return ids.get(0);}
 private static BigDecimal price(Object value){try{BigDecimal n=new BigDecimal(String.valueOf(value)).setScale(2,RoundingMode.UNNECESSARY);if(n.signum()<0||n.compareTo(new BigDecimal("9999999999.99"))>0)throw bad("价格超出范围");return n;}catch(NumberFormatException|ArithmeticException e){throw bad("价格应为非负的两位小数");}}
 private static int integer(Object value){try{return Integer.parseInt(String.valueOf(value));}catch(Exception e){throw bad("编号或版本无效");}}
 private static int stock(Object value){int n=integer(value);if(n<0||n>1000000)throw bad("库存超出范围");return n;}
 private static String text(Map<String,Object> in,String key,int max){Object raw=in.get(key);String value=raw==null?"":raw.toString().trim();if(value.isEmpty()||value.length()>max)throw bad("字段无效: "+key);return value;}
 private static void checkType(String type){if(!type.equals("书籍")&&!type.equals("课程"))throw bad("商品类型应为书籍或课程");}
 private static ResponseStatusException bad(String text){return new ResponseStatusException(HttpStatus.BAD_REQUEST,text);}
}
