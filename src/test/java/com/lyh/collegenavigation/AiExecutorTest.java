package com.lyh.collegenavigation;
import com.lyh.collegenavigation.ai.*;
import com.lyh.collegenavigation.config.*;
import com.lyh.collegenavigation.controller.*;
import org.junit.jupiter.api.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static org.junit.jupiter.api.Assertions.*;
class AiExecutorTest {
 @Test void dedicatedBoundedPoolRejectsRemovesCancelledQueuedTaskAndRecovers()throws Exception{
  AiSettings settings=new AiSettings();settings.setCoreThreads(1);settings.setMaxThreads(1);settings.setQueueCapacity(1);AiExecutor pool=new AiExecutor(settings);
  CountDownLatch entered=new CountDownLatch(1),release=new CountDownLatch(1),finished=new CountDownLatch(1);AtomicReference<String> thread=new AtomicReference<>();AtomicBoolean cancelledRan=new AtomicBoolean();
  try{
   pool.execute(new AiWork("one"),()->{thread.set(Thread.currentThread().getName());entered.countDown();try{release.await();}catch(InterruptedException e){Thread.currentThread().interrupt();}});assertTrue(entered.await(2,TimeUnit.SECONDS));
   AiWork queued=new AiWork("two");pool.execute(queued,()->cancelledRan.set(true));assertThrows(RejectedExecutionException.class,()->pool.execute(new AiWork("three"),()->{}));
   queued.cancel();pool.execute(new AiWork("four"),finished::countDown);release.countDown();assertTrue(finished.await(2,TimeUnit.SECONDS));assertTrue(thread.get().startsWith("college-ai-"));assertFalse(cancelledRan.get());
  }finally{release.countDown();pool.close();}
 }
 @Test void failedTaskAndShutdownDoNotLeakState()throws Exception{
  AiExecutor pool=new AiExecutor(new AiSettings());CountDownLatch failed=new CountDownLatch(1),next=new CountDownLatch(1);
  pool.execute(new AiWork("bad"),()->{failed.countDown();throw new IllegalStateException("fixture");});assertTrue(failed.await(2,TimeUnit.SECONDS));pool.execute(new AiWork("good"),next::countDown);assertTrue(next.await(2,TimeUnit.SECONDS));pool.close();assertThrows(RejectedExecutionException.class,()->pool.execute(new AiWork("closed"),()->{}));
 }
}
