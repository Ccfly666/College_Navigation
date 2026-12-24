package com.lyh.collegenavigation.service;
import java.util.*;
import java.math.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
/** Demonstration approval workflow. QR images never prove payment. */
@Service
public class RechargeService {
 private final JdbcTemplate db;private final WalletService wallet;private final TransactionTemplate tx;
 public RechargeService(JdbcTemplate db,WalletService wallet,PlatformTransactionManager manager){this.db=db;this.wallet=wallet;tx=new TransactionTemplate(manager);}
 public List<Map<String,Object>> list(String owner){return db.queryForList("SELECT id,amount,channel,status,created_at,reviewed_at FROM recharge_request WHERE owner=? ORDER BY id DESC LIMIT 100",owner);}
 public List<Map<String,Object>> queue(){return db.queryForList("SELECT id,owner,amount,channel,status,created_at,reviewed_at,reviewed_by FROM recharge_request ORDER BY id DESC LIMIT 200");}
 public Map<String,Object> submit(String owner,BigDecimal amount,String channel,String key){
  if(key==null||!key.matches("[A-Za-z0-9_-]{8,80}"))throw bad("无效请求编号");
  if(!Arrays.asList("WECHAT","ALIPAY").contains(channel))throw bad("请选择微信或支付宝");
  if(amount==null||amount.signum()<=0||amount.compareTo(new BigDecimal("10000"))>0)throw bad("单次充值须大于0且不超过10000元");
  final BigDecimal value;try{value=amount.setScale(2,RoundingMode.UNNECESSARY);}catch(ArithmeticException e){throw bad("金额最多保留两位小数");}
  return tx.execute(status->{
   // A per-user lock makes replay and first insertion atomic with content validation.
   db.queryForObject("SELECT username FROM user WHERE username=? FOR UPDATE",String.class,owner);
   List<Map<String,Object>> prior=db.queryForList("SELECT * FROM recharge_request WHERE owner=? AND request_key=?",owner,key);
   if(!prior.isEmpty()){Map<String,Object> row=prior.get(0);if(((BigDecimal)row.get("amount")).compareTo(value)!=0||!channel.equals(row.get("channel")))throw new ResponseStatusException(HttpStatus.CONFLICT,"同一请求编号不能更换金额或渠道");return row;}
   db.update("INSERT INTO recharge_request(owner,amount,channel,request_key) VALUES(?,?,?,?)",owner,value,channel,key);
   return db.queryForMap("SELECT * FROM recharge_request WHERE id=LAST_INSERT_ID()");
  });
 }
 public Map<String,Object> review(String admin,long id,boolean approve){
  return tx.execute(status->{
   List<Map<String,Object>> rows=db.queryForList("SELECT * FROM recharge_request WHERE id=? FOR UPDATE",id);
   if(rows.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"申请不存在");
   Map<String,Object> row=rows.get(0);String desired=approve?"APPROVED":"REJECTED";
   if(!"PENDING".equals(row.get("status"))){if(!desired.equals(row.get("status")))throw new ResponseStatusException(HttpStatus.CONFLICT,"申请已处理，不能变更");return row;}
   if(approve)wallet.recharge((String)row.get("owner"),(BigDecimal)row.get("amount"),"approved_recharge_"+id);
   db.update("UPDATE recharge_request SET status=?,reviewed_by=?,reviewed_at=CURRENT_TIMESTAMP WHERE id=?",desired,admin,id);
   return db.queryForMap("SELECT * FROM recharge_request WHERE id=?",id);
  });
 }
 private ResponseStatusException bad(String s){return new ResponseStatusException(HttpStatus.BAD_REQUEST,s);}
}
