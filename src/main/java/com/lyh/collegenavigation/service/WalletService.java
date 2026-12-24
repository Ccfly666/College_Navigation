package com.lyh.collegenavigation.service;

import com.lyh.collegenavigation.common.DbRows;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/** Demo funds only. All writers lock the same user row before checking an idempotency key. */
@Service
public class WalletService {
    private final JdbcTemplate db;
    private final TransactionTemplate tx;
    private static final BigDecimal MAX_BALANCE = new BigDecimal("999999999999.99");
    public WalletService(JdbcTemplate db, PlatformTransactionManager manager) {
        this.db=db; this.tx=new TransactionTemplate(manager);
    }
    public Map<String,Object> summary(String owner, int page) {
        int p=Math.max(1,Math.min(page,1000000));
        Map<String,Object> result=new LinkedHashMap<>();
        List<BigDecimal> amounts=db.queryForList("SELECT money FROM user WHERE username=?",BigDecimal.class,owner);
        if(amounts.isEmpty())throw fail(HttpStatus.NOT_FOUND,"用户不存在");
        long total=db.queryForObject("SELECT COUNT(*) FROM wallet_transaction WHERE username=?",Long.class,owner);
        p=(int)Math.min(p,Math.max(1,(total+9)/10));
        List<Map<String,Object>> rows=db.queryForList("SELECT id,transaction_type,amount,balance_before,balance_after,business_id,created_at,note FROM wallet_transaction WHERE username=? ORDER BY id DESC LIMIT 10 OFFSET ?",owner,(p-1)*10);
        rows.replaceAll(DbRows::lower);
        result.put("balance",amounts.get(0));result.put("records",rows);result.put("total",total);result.put("pageNum",p);result.put("pages",(total+9)/10);
        return result;
    }
    public Map<String,Object> recharge(String owner, BigDecimal amount, String key) {
        if(key==null||!key.matches("[A-Za-z0-9_-]{8,80}"))throw fail(HttpStatus.BAD_REQUEST,"请提供8至80位请求编号");
        BigDecimal value=amount(amount);
        if(value.compareTo(new BigDecimal("10000.00"))>0)throw fail(HttpStatus.BAD_REQUEST,"单次充值最多10000元");
        tx.execute(status->{
            BigDecimal before=lockBalance(owner);
            List<BigDecimal> prior=db.queryForList("SELECT amount FROM wallet_transaction WHERE username=? AND transaction_type='RECHARGE' AND request_key=?",BigDecimal.class,owner,key);
            if(!prior.isEmpty()) {
                if(prior.get(0).compareTo(value)!=0)throw fail(HttpStatus.CONFLICT,"同一请求编号不能更换金额");
                return null;
            }
            BigDecimal after=before.add(value);
            if(after.compareTo(MAX_BALANCE)>0)throw fail(HttpStatus.CONFLICT,"余额超出允许范围");
            db.update("UPDATE user SET money=? WHERE username=?",after,owner);
            ledger(owner,"RECHARGE",value,before,after,null,key,"演示充值审批入账，无真实支付");
            return null;
        });
        return summary(owner,1);
    }
    /** Called inside the order transaction after locking its row. Never debit outside that transaction. */
    public void payLocked(String owner,String orderNo,BigDecimal total) {
        if(!TransactionSynchronizationManager.isActualTransactionActive())throw new IllegalStateException("Wallet payment requires an order transaction");
        // The existing catalog permits free items: mark the order paid without a zero-value debit/ledger.
        if(total!=null && total.signum()==0)return;
        BigDecimal value=amount(total),before=lockBalance(owner);
        BigDecimal after=before.subtract(value);
        if(after.signum()<0)throw fail(HttpStatus.CONFLICT,"钱包余额不足，请先充值");
        int updated=db.update("UPDATE user SET money=money-? WHERE username=? AND money>=?",value,owner,value);
        if(updated!=1)throw fail(HttpStatus.CONFLICT,"钱包余额不足");
        ledger(owner,"ORDER_PAYMENT",value,before,after,orderNo,orderNo,"商城余额支付");
    }
    private BigDecimal lockBalance(String owner) {
        List<BigDecimal> values=db.queryForList("SELECT money FROM user WHERE username=? FOR UPDATE",BigDecimal.class,owner);
        if(values.isEmpty())throw fail(HttpStatus.NOT_FOUND,"用户不存在");
        if(values.get(0)==null)throw fail(HttpStatus.CONFLICT,"账户余额异常，请联系管理员");
        return values.get(0);
    }
    private BigDecimal amount(BigDecimal value) {
        if(value==null||value.signum()<=0||value.compareTo(MAX_BALANCE)>0)throw fail(HttpStatus.BAD_REQUEST,"金额必须大于0且在允许范围内");
        try{return value.setScale(2,RoundingMode.UNNECESSARY);}catch(ArithmeticException ex){throw fail(HttpStatus.BAD_REQUEST,"金额最多保留两位小数");}
    }
    private void ledger(String owner,String type,BigDecimal amount,BigDecimal before,BigDecimal after,String business,String key,String note) {
        db.update("INSERT INTO wallet_transaction(username,transaction_type,amount,balance_before,balance_after,business_id,request_key,note) VALUES(?,?,?,?,?,?,?,?)",owner,type,amount,before,after,business,key,note);
    }
    private ResponseStatusException fail(HttpStatus code,String message){return new ResponseStatusException(code,message);}
}
