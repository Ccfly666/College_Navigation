package com.lyh.collegenavigation.ai;
import com.lyh.collegenavigation.config.AiSettings;
import org.springframework.stereotype.Component;
import javax.annotation.PreDestroy;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
@Component
public class AiExecutor {
 private final ThreadPoolExecutor pool;private final Set<AiWork> tasks=ConcurrentHashMap.newKeySet();
 public AiExecutor(AiSettings settings){
  if(settings.getCoreThreads()<1||settings.getMaxThreads()<settings.getCoreThreads()||settings.getQueueCapacity()<1||settings.getKeepAliveSeconds()<1)throw new IllegalArgumentException("AI线程池参数无效");
  AtomicInteger sequence=new AtomicInteger();
  pool=new ThreadPoolExecutor(settings.getCoreThreads(),settings.getMaxThreads(),settings.getKeepAliveSeconds(),TimeUnit.SECONDS,new ArrayBlockingQueue<>(settings.getQueueCapacity()),r->new Thread(r,"college-ai-"+sequence.incrementAndGet()),new ThreadPoolExecutor.AbortPolicy());
 }
 public void execute(AiWork work,Runnable action){
  FutureTask<Void> task=new FutureTask<Void>(()->{work.check();action.run();return null;}){
   @Override protected void done(){pool.remove(this);tasks.remove(work);}
  };
  tasks.add(work);work.task(task);
  try{pool.execute(task);if(task.isCancelled())pool.remove(task);}
  catch(RejectedExecutionException e){task.cancel(false);throw e;}
 }
 @PreDestroy public void close(){pool.shutdown();for(AiWork task:tasks)task.cancel();pool.shutdownNow();try{pool.awaitTermination(5,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}}
}
