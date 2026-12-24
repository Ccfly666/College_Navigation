package com.lyh.collegenavigation.recommendation;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Typed request boundary; identity and calculated values never come from the client. */
public final class SmartTypes {
 private SmartTypes(){}
 public static ResponseStatusException bad(String msg){return new ResponseStatusException(HttpStatus.BAD_REQUEST,msg);}
 public static class Profile {
  public String province="",firstSubject="";
  public Integer score,rank;
  public List<String> secondarySubjects=new ArrayList<>();
  public Map<String,List<String>> must=new LinkedHashMap<>(),prefer=new LinkedHashMap<>(),exclude=new LinkedHashMap<>();
  public boolean useAssessment=false,useFavorites=true,useHistory=false;
  public boolean demoData=false;
  public String demoScenario="";
  public long version;
 }
 public static class Candidate {
  public long id,schoolId,majorId,relationId;
  public String identity,school,major,standardMajor,province,city,category,ownership,track,batch,group,requirement,source,dataset,interestCodes;
  public int year,minScore,difference,mask,provinceId;
  public Integer minRank;
  public List<String> tags=new ArrayList<>(),reasons=new ArrayList<>(),warnings=new ArrayList<>();
  public Map<String,Double> dimensions=new LinkedHashMap<>();
  public String risk;
  public double score,distance;
  public boolean locked,manual;
 }
 public static class Generate {
  public String strategy="COMPOSITE",risk="BALANCED";
  public int k=20,schoolCap=3;
  public boolean crossFill=false;
  public List<Item> items=new ArrayList<>();
  public List<Long> excluded=new ArrayList<>();
  public Long replaceId;
  public long profileVersion;
 }
 public static class Item {
  public long id; public boolean locked,manual;
 }
 public static class Save extends Generate {public String name;public Long id;public long version;}
 public static class Favorite {public String type;public long objectId;}
 public static class Event {public String requestKey;public Map<String,List<String>> objects=new LinkedHashMap<>();}
 public static class Assessment {public int[] answers;public boolean demo;}
 public static class Preview {
  public List<Candidate> items=new ArrayList<>(),invalid=new ArrayList<>();
  public Map<String,Integer> requested=new LinkedHashMap<>(),actual=new LinkedHashMap<>(),missing=new LinkedHashMap<>();
  public Map<String,Object> diff=new LinkedHashMap<>();
  public long profileVersion;
  public int candidates;
  public String algorithm="smart-2025-v1",dataVersion="2025-record-level";
  public Profile profile;
  public Generate settings;
  public List<String> notices=new ArrayList<>();
 }
}
