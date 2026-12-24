package com.lyh.collegenavigation.controller;
import com.lyh.collegenavigation.agent.VolunteerAgent;
import com.lyh.collegenavigation.agent.memory.AgentStore;
import com.lyh.collegenavigation.agent.rag.KnowledgeSearch;
import com.lyh.collegenavigation.recommendation.SmartTypes;

import com.lyh.collegenavigation.common.Result;
import com.lyh.collegenavigation.ai.*;
import com.lyh.collegenavigation.config.*;
import com.lyh.collegenavigation.controller.*;
import com.lyh.collegenavigation.security.CurrentUser;
import com.lyh.collegenavigation.recommendation.SmartService;
import com.lyh.collegenavigation.recommendation.SmartTypes.Generate;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;

import static com.lyh.collegenavigation.agent.memory.AgentStore.map;
import static com.lyh.collegenavigation.recommendation.SmartTypes.bad;

@RestController
@RequestMapping("/api/agent")
public class AgentController {
    private static final long TIMEOUT_MS=115000;
    private final AgentStore store;
    private final VolunteerAgent agent;
    private final CurrentUser users;
    private final SmartService smart;
    private final KnowledgeSearch knowledge;
    private final CloudAiClient model;
    private final AiExecutor executor;
    private final AiRateLimiter limiter;
    private final Map<String,AiWork> active=new ConcurrentHashMap<>();

    public AgentController(AgentStore store,VolunteerAgent agent,CurrentUser users,SmartService smart,KnowledgeSearch knowledge,
                           CloudAiClient model,AiExecutor executor,AiRateLimiter limiter) {
        this.store=store;this.agent=agent;this.users=users;this.smart=smart;this.knowledge=knowledge;this.model=model;
        this.executor=executor;this.limiter=limiter;
    }

    private String owner(){return users.require(null);}

    @GetMapping("/status") public Result status() {
        return Result.success(map("configured",model.configured(),"model",model.model(),"knowledge",knowledge.status(),"year",2025));
    }
    @GetMapping("/sessions") public Result sessions(){return Result.success(store.sessions(owner()));}
    @PostMapping("/sessions") public Result create(){return Result.success(store.create(owner()));}
    @GetMapping("/sessions/{id}/messages") public Result messages(@PathVariable String id){return Result.success(store.messages(owner(),id));}
    @DeleteMapping("/sessions/{id}") public Result delete(@PathVariable String id) {
        String owner=owner();
        store.requireSession(owner,id);
        AiWork work=active.remove(id);
        if(work!=null)work.cancel();
        store.delete(owner,id);
        return Result.success(null);
    }

    @GetMapping("/memories") public Result memories(){return Result.success(store.memories(owner()));}
    @DeleteMapping("/memories/{id}") public Result forget(@PathVariable long id){
        store.forget(owner(),id);return Result.success(null);
    }
    @PostMapping("/sessions/{id}/memory/{messageId}") public Result remember(@PathVariable String id,@PathVariable long messageId,@RequestBody Confirmation input) {
        if(!input.confirmed)throw bad("请明确确认对话偏好");
        store.confirmMemory(owner(),id,messageId);return Result.success(null);
    }

    @PostMapping("/sessions/{id}/preview/{token}/confirm") public Result confirm(@PathVariable String id,@PathVariable String token,@RequestBody Confirmation input) {
        if(!input.confirmed)throw bad("请先确认方案");
        if(input.name!=null&&input.name.length()>100)throw bad("方案名称不能超过100字");
        return Result.success(store.confirmPlan(owner(),id,token,input.name,input.overwrite,smart));
    }

    @PostMapping(value="/sessions/{id}/ask",consumes=MediaType.APPLICATION_JSON_VALUE,produces=MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> ask(@PathVariable String id,@RequestBody Question input) {
        String owner=owner();
        store.requireSession(owner,id);
        if(input==null)throw bad("请输入问题");
        final String question;
        try {question=AiChatService.validate(input.content);}
        catch(AiFailure e){throw bad(e.getMessage());}
        if(input.draft!=null&&(input.draft.items==null||input.draft.items.size()>100||input.draft.excluded==null||input.draft.excluded.size()>2000))throw bad("附件中的志愿条目超出限制");
        AiWork work=new AiWork(input.requestId==null?UUID.randomUUID().toString():input.requestId);
        if(!work.id().matches("[0-9a-fA-F-]{36}"))throw bad("请求编号格式无效");
        if(active.putIfAbsent(id,work)!=null) throw new ResponseStatusException(HttpStatus.CONFLICT,"该会话正在生成回答");
        SseEmitter emitter=new SseEmitter(TIMEOUT_MS);
        emitter.onCompletion(()->cancel(id,work));
        emitter.onTimeout(()->{cancel(id,work);emitter.complete();});
        emitter.onError(e->cancel(id,work));
        try {
            AiRateLimiter.Decision decision=limiter.allow(owner);
            if(!decision.allowed) {
                active.remove(id,work);
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "提问过于频繁，请"+Math.max(1,(decision.retryAfterMs+999)/1000)+"秒后重试");
            }
            executor.execute(work,()->{
                try {
                    send(emitter,"start",map("requestId",work.id()));
                    agent.ask(owner,id,work.id(),question,input.draft,work,(type,payload)->send(emitter,type,payload));
                } catch(AiFailure e) {
                    if(!work.cancelled()) sendError(emitter,e.getCode(),e.getMessage());
                } catch(Exception e) {
                    if(!work.cancelled()) {
                        org.slf4j.LoggerFactory.getLogger(AgentController.class).warn("Agent request failed: {}",e.getClass().getSimpleName());
                        sendError(emitter,"AI_AGENT_ERROR","这次咨询未完成，请重试");
                    }
                } finally {
                    active.remove(id,work);
                    emitter.complete();
                }
            });
        } catch(RejectedExecutionException e) {
            cancel(id,work);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"咨询任务已满，请稍后再试");
        } catch(RuntimeException e) {
            cancel(id,work);throw e;
        }
        return ResponseEntity.ok().header("X-Accel-Buffering","no").header("Cache-Control","no-cache").body(emitter);
    }

    @PostMapping("/sessions/{id}/stop") public Result stop(@PathVariable String id,@RequestBody Question input) {
        store.requireSession(owner(),id);
        AiWork work=active.get(id);
        if(work!=null&&work.id().equals(input.requestId)) cancel(id,work);
        return Result.success(null);
    }

    private void cancel(String session,AiWork work) {if(active.remove(session,work))work.cancel();}
    private static void send(SseEmitter emitter,String name,Object payload)throws IOException {
        emitter.send(SseEmitter.event().name(name).data(payload,MediaType.APPLICATION_JSON));
    }
    private static void sendError(SseEmitter emitter,String code,String message) {
        try{send(emitter,"error",map("code",code,"message",message));}catch(IOException|IllegalStateException ignored){}
    }

    public static class Question {public String content,requestId;public Generate draft;}
    public static class Confirmation {public boolean confirmed,overwrite;public String name;}
}

