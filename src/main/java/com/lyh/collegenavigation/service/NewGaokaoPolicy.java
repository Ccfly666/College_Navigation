package com.lyh.collegenavigation.service;
import com.fasterxml.jackson.databind.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.io.*;
import java.util.*;
/** One policy file is shared by server validation and the volunteer page. */
@Component
public class NewGaokaoPolicy {
 private final Map<String,Integer> firstExamYears=new LinkedHashMap<>();
 private final Map<String,String> unsupported=new LinkedHashMap<>();private final String version;
 public NewGaokaoPolicy(ObjectMapper json)throws IOException{
  try(InputStream input=new ClassPathResource("static/data/volunteer-312-policy.json").getInputStream()){
   JsonNode policy=json.readTree(input);version=policy.path("version").asText();
   if(!"3+1+2".equals(policy.path("mode").asText())||version.isEmpty())throw new IOException("志愿导航制度配置无效");
   policy.path("firstExamYears").fields().forEachRemaining(e->{int year=e.getValue().asInt();if(year<2021||year>2100)throw new IllegalArgumentException("改革年份配置无效");firstExamYears.put(e.getKey(),year);});
   policy.path("unsupportedProvinces").fields().forEachRemaining(e->unsupported.put(e.getKey(),e.getValue().asText()));
  }
 }
 public String version(){return version;}
 public int firstExamYear(String province){
  Integer year=firstExamYears.get(province);if(year!=null)return year;
  String mode=unsupported.get(province);
  throw new ResponseStatusException(HttpStatus.BAD_REQUEST,mode==null?"暂不支持该考生省份，请选择3+1+2省份":province+"（"+mode+"）暂不支持当前3+1+2志愿导航");
 }
}
