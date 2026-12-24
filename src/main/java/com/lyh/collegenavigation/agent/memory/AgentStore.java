package com.lyh.collegenavigation.agent.memory;
import com.lyh.collegenavigation.agent.tool.AgentTools;
import com.lyh.collegenavigation.recommendation.SmartTypes;

import com.fasterxml.jackson.databind.*;
import com.lyh.collegenavigation.recommendation.SmartService;
import com.lyh.collegenavigation.recommendation.SmartTypes.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Repository
public class AgentStore {
    static final int SHORT_MINUTES = 30;
    private final JdbcTemplate database;
    private final ObjectMapper json;
    private final StringRedisTemplate redis;
    private final TransactionTemplate transactions;
    private final String namespace;
    private volatile long redisRetry;

    public AgentStore(JdbcTemplate database,ObjectMapper json,StringRedisTemplate redis,PlatformTransactionManager manager,
                      @Value("${backend.cache.scope:${spring.datasource.url:local}}") String scope) {
        this.database=database;
        this.json=json;
        this.redis=redis;
        transactions=new TransactionTemplate(manager);
        namespace="college:agent:"+UUID.nameUUIDFromBytes(scope.getBytes(java.nio.charset.StandardCharsets.UTF_8))+":";
    }

    public List<Map<String,Object>> sessions(String owner) {
        return database.queryForList("SELECT id,title,updated_at,demo FROM ai_session WHERE owner=? ORDER BY updated_at DESC,id LIMIT 100",owner);
    }

    public Map<String,Object> create(String owner) {
        String id=UUID.randomUUID().toString();
        database.update("INSERT INTO ai_session(id,owner,title) VALUES(?,?,?)",id,owner,"新会话");
        return map("id",id,"title","新会话");
    }

    public void requireSession(String owner,String sessionId) {
        if (sessionId == null || !sessionId.matches("[0-9a-f-]{36}") ||
            database.queryForObject("SELECT COUNT(*) FROM ai_session WHERE owner=? AND id=?",Integer.class,owner,sessionId)!=1)
            throw missing("会话不存在");
    }

    public void delete(String owner,String id) {
        if(database.update("DELETE FROM ai_session WHERE id=? AND owner=?",id,owner)!=1) throw missing("会话不存在");
        cached(() -> {redis.delete(key(owner,id));return null;},null);
    }

    public List<Map<String,Object>> messages(String owner,String id) {
        requireSession(owner,id);
        List<Map<String,Object>> rows=database.queryForList(
            "SELECT id,role,content,artifacts,preview_id,saved_plan_id,created_at FROM ai_message WHERE session_id=? ORDER BY id DESC LIMIT 100",id);
        Collections.reverse(rows);
        for (Map<String,Object> row:rows) {
            Object raw=row.remove("artifacts");
            JsonNode artifacts=raw==null?json.createObjectNode():node(raw.toString());
            if(artifacts.path("preview").isObject()) {
                ((com.fasterxml.jackson.databind.node.ObjectNode) artifacts.path("preview")).remove(Arrays.asList("input","profile"));
            }
            row.put("artifacts",artifacts);
        }
        return rows;
    }

    public static class Context {
        public List<Map<String,Object>> messages = new ArrayList<>();
        public AgentTools.State state = new AgentTools.State();
    }

    public Context context(String owner,String id) {
        requireSession(owner,id);
        String cached=cached(() -> redis.opsForValue().get(key(owner,id)),null);
        if(cached!=null) return read(cached,Context.class);
        Context out=new Context();
        List<Map<String,Object>> rows=database.queryForList(
            "SELECT role,content,state_json,created_at FROM ai_message WHERE session_id=? ORDER BY id DESC LIMIT 20",id);
        if(!rows.isEmpty()) {
            Map<String,Object> last=rows.get(0);
            if(last.get("state_json")!=null && ((Timestamp)last.get("created_at")).toInstant().isAfter(Instant.now().minus(Duration.ofMinutes(SHORT_MINUTES)))) {
                out.state=read(last.get("state_json").toString(),AgentTools.State.class);
            }
        }
        Collections.reverse(rows);
        for(Map<String,Object> row:rows) {
            String content=row.get("content").toString();
            out.messages.add(map("role",row.get("role"),"content",truncate(content,1800)));
        }
        return out;
    }

    public void commit(String owner,String id,String requestId,String question,String answer,Context context,
                       Map<String,Object> artifacts,String previewId,Runnable checkActive) {
        transactions.executeWithoutResult(status -> {
            List<String> owned=database.queryForList("SELECT title FROM ai_session WHERE id=? AND owner=? FOR UPDATE",String.class,id,owner);
            if(owned.isEmpty()) throw missing("会话不存在");
            checkActive.run();
            database.update("INSERT INTO ai_message(session_id,request_id,role,content) VALUES(?,?,?,?)",id,requestId,"user",question);
            database.update("INSERT INTO ai_message(session_id,request_id,role,content,artifacts,state_json,preview_id) VALUES(?,?,?,?,?,?,?)",
                id,requestId,"assistant",answer,encode(artifacts),encode(context.state),previewId);
            String title="新会话".equals(owned.get(0))?truncate(question.replaceAll("\\s+"," "),28):owned.get(0);
            database.update("UPDATE ai_session SET title=?,updated_at=CURRENT_TIMESTAMP(3) WHERE id=?",title,id);
        });
        context.messages.add(map("role","user","content",truncate(question,1800)));
        context.messages.add(map("role","assistant","content",truncate(answer,1800)));
        while(context.messages.size()>20) context.messages.remove(0);
        cached(() -> {redis.opsForValue().set(key(owner,id),encode(context),Duration.ofMinutes(SHORT_MINUTES));return null;},null);
    }

    public List<Map<String,Object>> memories(String owner) {
        List<Map<String,Object>> rows=database.queryForList(
            "SELECT id,dimension_name AS dimension,preference_mode AS mode,preference_json,demo,updated_at FROM ai_user_memory WHERE owner=? ORDER BY id",owner);
        Map<String,String> majorNames=new HashMap<>();
        if(rows.stream().anyMatch(row->"major".equals(row.get("dimension")))) {
            for(Map<String,Object> major:database.queryForList("SELECT id,major_name FROM major"))
                majorNames.put(major.get("id").toString(),major.get("major_name").toString());
        }
        for(Map<String,Object> row:rows) {
            JsonNode values=node(row.remove("preference_json").toString());
            row.put("values",values);
            List<String> labels=new ArrayList<>();
            values.forEach(v->labels.add("major".equals(row.get("dimension"))?
                majorNames.getOrDefault(v.asText(),v.asText()):v.asText()));
            row.put("labels",labels);
        }
        return rows;
    }

    public void forget(String owner,long id) {
        if(database.update("DELETE FROM ai_user_memory WHERE id=? AND owner=?",id,owner)!=1) throw missing("偏好不存在");
    }

    public void confirmMemory(String owner,String session,long messageId) {
        requireSession(owner,session);
        List<String> rows=database.queryForList("SELECT artifacts FROM ai_message WHERE session_id=? AND id=? AND role='assistant'",String.class,session,messageId);
        if(rows.isEmpty()) throw missing("偏好预览不存在");
        JsonNode memory=node(rows.get(0)).path("memory");
        if(!memory.isObject()) throw missing("偏好预览不存在");
        String dimension=memory.path("dimension").asText(), mode=memory.path("mode").asText();
        if("forget".equals(mode)) database.update("DELETE FROM ai_user_memory WHERE owner=? AND dimension_name=?",owner,dimension);
        else database.update("INSERT INTO ai_user_memory(owner,dimension_name,preference_mode,preference_json) VALUES(?,?,?,?) " +
                "ON DUPLICATE KEY UPDATE preference_json=VALUES(preference_json),demo=FALSE,updated_at=CURRENT_TIMESTAMP(3)",
                owner,dimension,mode,encode(memory.path("values")));
    }

    public Map<String,Object> confirmPlan(String owner,String id,String token,String name,boolean overwrite,SmartService smart) {
        requireSession(owner,id);
        return transactions.execute(status -> {
            List<Map<String,Object>> rows=database.queryForList(
                "SELECT m.id,m.artifacts,m.saved_plan_id,m.created_at FROM ai_message m JOIN ai_session s ON s.id=m.session_id "+
                "WHERE s.owner=? AND s.id=? AND m.preview_id=? FOR UPDATE",owner,id,token);
            if(rows.isEmpty()) throw missing("方案预览不存在");
            Map<String,Object> row=rows.get(0);
            Number saved=(Number)row.get("saved_plan_id");
            if(saved!=null) return map("id",saved,"alreadySaved",true);
            if(((Timestamp)row.get("created_at")).toInstant().isBefore(Instant.now().minus(Duration.ofMinutes(SHORT_MINUTES))))
                throw new ResponseStatusException(HttpStatus.CONFLICT,"预览已过期，请重新生成");
            JsonNode preview=node(row.get("artifacts").toString()).path("preview");
            Save input=read(preview.path("input").toString(),Save.class);
            Profile effective=read(preview.path("profile").toString(),Profile.class);
            input.name=name;
            if(!overwrite){input.id=null;input.version=0;}
            else if(input.id==null)throw new IllegalArgumentException("该预览未关联已保存方案");
            Map<String,Object> result=smart.saveForAgent(owner,input,effective);
            database.update("UPDATE ai_message SET saved_plan_id=? WHERE id=?",result.get("id"),row.get("id"));
            return map("id",result.get("id"),"name",result.get("name"),"alreadySaved",false);
        });
    }

    public void log(String id,String requestId,String tool,String outcome,long ms) {
        database.update("INSERT INTO ai_tool_call_log(session_id,request_id,tool_name,outcome,elapsed_ms) VALUES(?,?,?,?,?)",
            id,requestId,truncate(tool,50),outcome,Math.min(Integer.MAX_VALUE,ms));
    }

    public String encode(Object value) {
        try {return json.writeValueAsString(value);}catch(Exception e){throw new IllegalStateException("Agent 数据无法编码",e);}
    }

    public JsonNode node(String value) {
        try {return json.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(value);}
        catch(Exception e){throw new IllegalArgumentException("JSON 参数无效");}
    }

    public <T> T read(String value,Class<T> type) {
        try {return json.readValue(value,type);}catch(Exception e){throw new IllegalStateException("Agent 数据无法解析",e);}
    }

    private String key(String owner,String session) {
        return namespace+"session:"+UUID.nameUUIDFromBytes(owner.getBytes(java.nio.charset.StandardCharsets.UTF_8))+":"+session;
    }

    private <T> T cached(java.util.function.Supplier<T> call,T fallback) {
        if(System.nanoTime()<redisRetry) return fallback;
        try{return call.get();}
        catch(RuntimeException e){redisRetry=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10);return fallback;}
    }

    public static Map<String,Object> map(Object... pairs) {
        Map<String,Object> result=new LinkedHashMap<>();
        for(int i=0;i<pairs.length;i+=2) result.put((String)pairs[i],pairs[i+1]);
        return result;
    }

    public static String truncate(String value,int length) {
        int count=value.codePointCount(0,value.length());
        return count<=length?value:value.substring(0,value.offsetByCodePoints(0,length));
    }

    public static ResponseStatusException missing(String reason){return new ResponseStatusException(HttpStatus.NOT_FOUND,reason);}
}

