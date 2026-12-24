package com.lyh.collegenavigation.mapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.*;
import org.springframework.stereotype.Repository;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;
@Repository
public class OutboxRepository {
 private final JdbcTemplate db;
 public OutboxRepository(JdbcTemplate db){this.db=db;}
 public long record(String type,String key,String payload){KeyHolder holder=new GeneratedKeyHolder();db.update(c->{PreparedStatement p=c.prepareStatement("INSERT INTO backend_outbox(event_type,aggregate_key,payload,status,created_at,next_attempt_at) VALUES(?,?,?,'NEW',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",new String[]{"id"});p.setString(1,type);p.setString(2,key);p.setString(3,payload);return p;},holder);return holder.getKey().longValue();}
 public List<Map<String,Object>> pending(boolean includeOrders){return db.queryForList("SELECT * FROM backend_outbox WHERE status='NEW' AND next_attempt_at<=CURRENT_TIMESTAMP AND (claimed_until IS NULL OR claimed_until<CURRENT_TIMESTAMP) "+(includeOrders?"":"AND event_type='CACHE_INVALIDATE' ")+"ORDER BY id LIMIT 100");}
 public boolean claim(long id){Timestamp until=Timestamp.valueOf(now().plusSeconds(30));return db.update("UPDATE backend_outbox SET claimed_until=?,attempts=attempts+1 WHERE id=? AND status='NEW' AND (claimed_until IS NULL OR claimed_until<CURRENT_TIMESTAMP)",until,id)==1;}
 @org.springframework.transaction.annotation.Transactional(propagation=org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
 public void sent(long id){db.update("UPDATE backend_outbox SET status='SENT',sent_at=CURRENT_TIMESTAMP,claimed_until=NULL WHERE id=? AND status='NEW'",id);}
 public void retry(long id,String reason){db.update("UPDATE backend_outbox SET claimed_until=NULL,next_attempt_at=?,last_error=? WHERE id=? AND status='NEW'",Timestamp.valueOf(now().plusSeconds(10)),reason.substring(0,Math.min(200,reason.length())),id);}
 public LocalDateTime now(){return db.queryForObject("SELECT CURRENT_TIMESTAMP",Timestamp.class).toLocalDateTime();}
}
