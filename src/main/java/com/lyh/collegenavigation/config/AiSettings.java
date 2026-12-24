package com.lyh.collegenavigation.config;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
@Component
@ConfigurationProperties(prefix="backend.ai")
public class AiSettings {
 private String endpoint="https://open.bigmodel.cn/api/paas/v4/chat/completions",model="glm-4-flash-250414",apiKey="";
 private String apiKeyFile=System.getProperty("user.dir")+"/runtime/config/ai-api-key.txt";
 private int connectTimeoutMs=5000,readTimeoutMs=45000,maxTokens=1024,historyTurns=6,maxConcurrent=1;
 private boolean disableThinking=false;
 private int coreThreads=2,maxThreads=4,queueCapacity=16,keepAliveSeconds=60;
 private int rateLimit=5;private long rateWindowMs=60000;
 public int getCoreThreads(){return coreThreads;}public void setCoreThreads(int v){coreThreads=v;}
 public int getMaxThreads(){return maxThreads;}public void setMaxThreads(int v){maxThreads=v;}
 public int getQueueCapacity(){return queueCapacity;}public void setQueueCapacity(int v){queueCapacity=v;}
 public int getKeepAliveSeconds(){return keepAliveSeconds;}public void setKeepAliveSeconds(int v){keepAliveSeconds=v;}
 public int getRateLimit(){return rateLimit;}public void setRateLimit(int v){rateLimit=v;}
 public long getRateWindowMs(){return rateWindowMs;}public void setRateWindowMs(long v){rateWindowMs=v;}

 public String getEndpoint(){return endpoint;} public void setEndpoint(String v){endpoint=v;}
 public String getModel(){return model;} public void setModel(String v){model=v;}
 public String getApiKey(){return apiKey;} public void setApiKey(String v){apiKey=v;}
 public String getApiKeyFile(){return apiKeyFile;} public void setApiKeyFile(String v){apiKeyFile=v;}
 public int getConnectTimeoutMs(){return connectTimeoutMs;} public void setConnectTimeoutMs(int v){connectTimeoutMs=v;}
 public int getReadTimeoutMs(){return readTimeoutMs;} public void setReadTimeoutMs(int v){readTimeoutMs=v;}
 public int getMaxTokens(){return maxTokens;} public void setMaxTokens(int v){maxTokens=v;}
 public int getHistoryTurns(){return historyTurns;} public void setHistoryTurns(int v){historyTurns=v;}
 public int getMaxConcurrent(){return maxConcurrent;} public void setMaxConcurrent(int v){maxConcurrent=v;}
 public boolean isDisableThinking(){return disableThinking;} public void setDisableThinking(boolean v){disableThinking=v;}
}
