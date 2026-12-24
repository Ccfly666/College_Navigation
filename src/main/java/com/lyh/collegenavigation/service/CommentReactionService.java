package com.lyh.collegenavigation.service;
import com.lyh.collegenavigation.entity.UserComment;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
@Service
public class CommentReactionService {
    private final JdbcTemplate db;private final TransactionTemplate tx;
    public CommentReactionService(JdbcTemplate db,PlatformTransactionManager manager){this.db=db;this.tx=new TransactionTemplate(manager);}
    /** One batch aggregate for a page. The old good/bad columns remain historical baseline counts. */
    public void enrich(List<UserComment> comments,String owner) {
        if(comments.isEmpty())return;
        String marks=String.join(",",Collections.nCopies(comments.size(),"?"));
        List<Object> args=new ArrayList<>();args.add(owner);
        Map<Integer,UserComment> byId=new HashMap<>();for(UserComment c:comments){args.add(c.getId());byId.put(c.getId(),c);}
        db.query("SELECT comment_id,SUM(CASE WHEN reaction_type=1 THEN 1 ELSE 0 END) likes,SUM(CASE WHEN reaction_type=-1 THEN 1 ELSE 0 END) dislikes,MAX(CASE WHEN username=? THEN reaction_type ELSE NULL END) mine FROM comment_reaction WHERE comment_id IN ("+marks+") GROUP BY comment_id",rs->{
            UserComment c=byId.get(rs.getInt("comment_id"));c.setGood(c.getGood()+rs.getInt("likes"));c.setBad(c.getBad()+rs.getInt("dislikes"));c.setReaction(rs.getInt("mine"));
        },args.toArray());
    }
    public UserComment set(String owner,int id,Integer target) {
        if(id<1||target==null||target < -1||target>1)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"评价状态只能是-1、0、1");
        return tx.execute(status->{
            // Serializes reaction updates and admin deletion, including the initially absent relation.
            List<UserComment> rows=db.query("SELECT id,good,bad FROM user_comment WHERE id=? FOR UPDATE",(rs,n)->{UserComment c=new UserComment();c.setId(rs.getInt(1));c.setGood(rs.getInt(2));c.setBad(rs.getInt(3));return c;},id);
            if(rows.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"评论不存在");
            db.update("DELETE FROM comment_reaction WHERE comment_id=? AND username=?",id,owner);
            if(target!=0)db.update("INSERT INTO comment_reaction(comment_id,username,reaction_type) VALUES(?,?,?)",id,owner,target);
            enrich(rows,owner);return rows.get(0);
        });
    }
}
