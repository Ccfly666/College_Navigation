package com.lyh.collegenavigation.service;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import javax.annotation.PostConstruct;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
/** Java replacement for the two offline MapReduce jobs. Computed once at startup. */
@Service
public class MajorStatisticsService {
    private final Map<String, List<Double>> abilities = new TreeMap<>();
    private final Map<String, Map<String, double[]>> salaries = new TreeMap<>();
    @PostConstruct
    public void initialize() throws IOException {
        try (BufferedReader reader=reader("statistics/major_ability.txt")) {
            String line;
            while((line=reader.readLine())!=null) {
                if(line.trim().isEmpty()) continue;
                String[] fields=line.split(",");
                if(fields.length!=18) throw new IOException("Invalid ability input: expected 18 fields");
                int weight=fields[2].equals("本科生")?1:fields[2].equals("研究生")?2:fields[2].equals("博士")?3:4;
                List<Double> sums=abilities.computeIfAbsent(fields[1], k -> new ArrayList<>(Collections.nCopies(15,0.0)));
                for(int i=0;i<15;i++) sums.set(i,sums.get(i)+Double.parseDouble(fields[i+3])*weight);
            }
        }
        // Preserve the historical report's /15 normalization so charts keep the same scale.
        abilities.values().forEach(values -> { for(int i=0;i<values.size();i++) values.set(i,round(values.get(i)/15)); });
        try (BufferedReader reader=reader("statistics/Hot_job_salary.txt")) {
            String line;
            while((line=reader.readLine())!=null) {
                if(line.trim().isEmpty()) continue;
                String[] fields=line.split(",");
                if(fields.length!=5) throw new IOException("Invalid salary input: expected 5 fields");
                double[] aggregate=salaries.computeIfAbsent(fields[1],k->new TreeMap<>()).computeIfAbsent(fields[2],k->new double[2]);
                aggregate[0]+=Double.parseDouble(fields[4]); aggregate[1]++;
            }
        }
    }
    private BufferedReader reader(String path) throws IOException {
        return new BufferedReader(new InputStreamReader(new ClassPathResource(path).getInputStream(),StandardCharsets.UTF_8));
    }
    private static double round(double value) { return BigDecimal.valueOf(value).setScale(2,RoundingMode.HALF_UP).doubleValue(); }
    public JSONArray abilities(String subject) {
        JSONArray result=new JSONArray();
        if(subject==null || subject.trim().isEmpty()) return result;
        String key=("金融".equals(subject)||"金融类".equals(subject))?"金融学":abilities.containsKey(subject)?subject:subject+"类";
        List<Double> values=abilities.get(key);
        if(values!=null) { JSONObject row=new JSONObject(); row.put("subject",key); row.put("value",new ArrayList<>(values)); result.add(row); }
        return result;
    }
    public JSONArray salaries(String subject) {
        JSONArray result=new JSONArray();
        if(subject==null || subject.trim().isEmpty()) return result;
        String key=salaries.containsKey(subject)?subject:subject+"类";
        Map<String,double[]> jobs=salaries.get(key);
        if(jobs!=null) jobs.forEach((job,aggregate)-> { JSONObject row=new JSONObject(); row.put("subject",key); row.put("job",job); row.put("salary",round(aggregate[0]/aggregate[1])); result.add(row); });
        return result;
    }
}
