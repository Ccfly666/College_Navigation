package com.lyh.collegenavigation.config;
import java.util.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
@Component
@ConfigurationProperties(prefix="backend.smart")
public class SmartRules {
 private int reachMin=-15,matchMin=0,safeMin=15,safeMax=35;
 public int getReachMin(){return reachMin;} public void setReachMin(int v){reachMin=v;}
 public int getMatchMin(){return matchMin;} public void setMatchMin(int v){matchMin=v;}
 public int getSafeMin(){return safeMin;} public void setSafeMin(int v){safeMin=v;}
 public int getSafeMax(){return safeMax;} public void setSafeMax(int v){safeMax=v;}
 private Map<String,List<Double>> weights=new LinkedHashMap<>(),ratios=new LinkedHashMap<>();
 private Map<String,List<String>> related=new LinkedHashMap<>();
 public SmartRules(){
  weights.put("COMPOSITE",Arrays.asList(30.,15.,15.,15.,10.,5.));
  weights.put("MAJOR",Arrays.asList(50.,5.,10.,10.,10.,5.));
  weights.put("SCHOOL",Arrays.asList(15.,5.,45.,15.,5.,5.));
  weights.put("REGION",Arrays.asList(15.,45.,10.,10.,5.,5.));
  ratios.put("AGGRESSIVE",Arrays.asList(.4,.4,.2));
  ratios.put("BALANCED",Arrays.asList(.25,.5,.25));
  ratios.put("CONSERVATIVE",Arrays.asList(.15,.45,.4));
  // Maintained preference heuristic, not an official equivalence of qualifications.
  related.put("计算机类",Arrays.asList("电子信息类"));related.put("电子信息类",Arrays.asList("计算机类"));
  related.put("数学类",Arrays.asList("统计学类"));related.put("统计学类",Arrays.asList("数学类"));
  related.put("自动化类",Arrays.asList("电气类"));related.put("电气类",Arrays.asList("自动化类"));
 }
 public Map<String,List<Double>> getWeights(){return weights;}public void setWeights(Map<String,List<Double>> v){weights=v;}
 public Map<String,List<Double>> getRatios(){return ratios;}public void setRatios(Map<String,List<Double>> v){ratios=v;}
 public Map<String,List<String>> getRelated(){return related;}public void setRelated(Map<String,List<String>> v){related=v;}
}
