package com.lyh.collegenavigation;
import com.lyh.collegenavigation.service.SentimentService;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class SentimentParityTest {
 @Test void matchesOriginalPythonModelAndPreprocessing() throws Exception {
  SentimentService sentiment=new SentimentService();sentiment.initialize();
  ObjectMapper json=new ObjectMapper();JsonNode cases;
  try(java.io.InputStream input=new ClassPathResource("sentiment-reference.json").getInputStream()) { cases=json.readTree(input); }
  List<Map<String,Object>> mismatches=new ArrayList<>();
  for(JsonNode example:cases) {
   assertEquals(example.get("prediction").asInt(),sentiment.predictNormalized(example.get("normalized").asText()));
   if(example.get("prediction").asInt()!=sentiment.predict(example.get("text").asText())) {
    Map<String,Object> row=new LinkedHashMap<>();row.put("reference",example);row.put("javaNormalized",sentiment.normalize(example.get("text").asText()));mismatches.add(row);
   }
  }
  json.writeValue(new java.io.File("target/sentiment-mismatches.json"),mismatches);
  assertEquals(0,mismatches.size(),"Java/Python prediction mismatch; see target/sentiment-mismatches.json");
 }
}
