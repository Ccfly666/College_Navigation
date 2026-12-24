package com.lyh.collegenavigation.ai;
import org.apache.http.client.methods.HttpRequestBase;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.*;
/** One generation's cancellation handle: no request-thread or SecurityContext dependency. */
public final class AiWork {
 private final String requestId;private final AtomicBoolean cancelled=new AtomicBoolean();
 private final AtomicReference<HttpRequestBase> http=new AtomicReference<>();private volatile Future<?> task;
 public AiWork(String requestId){this.requestId=requestId;}public String id(){return requestId;}
 public boolean cancelled(){return cancelled.get();}
 public void check(){if(cancelled()||Thread.currentThread().isInterrupted())throw new AiFailure("AI_CANCELLED","本次回答已取消");}
 public void bind(HttpRequestBase request){http.set(request);if(cancelled()){request.abort();check();}}
 public void unbind(HttpRequestBase request){http.compareAndSet(request,null);}
 void task(Future<?> value){task=value;if(cancelled())value.cancel(true);}
 public void cancel(){cancelled.set(true);HttpRequestBase request=http.get();if(request!=null)request.abort();Future<?> future=task;if(future!=null)future.cancel(true);}
}
