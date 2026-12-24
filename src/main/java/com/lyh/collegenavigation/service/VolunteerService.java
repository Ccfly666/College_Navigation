package com.lyh.collegenavigation.service;
import com.lyh.collegenavigation.cache.QueryCache;
import com.lyh.collegenavigation.common.*;
import com.lyh.collegenavigation.dto.*;
import com.lyh.collegenavigation.entity.*;
import com.lyh.collegenavigation.mapper.VolunteerMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
@Service
public class VolunteerService {
    private final NewGaokaoPolicy policy;
    private final VolunteerMapper mapper;
    private final PaginationService pagination;
    private final com.lyh.collegenavigation.cache.QueryCache cache;
    public VolunteerService(VolunteerMapper mapper, PaginationService pagination, com.lyh.collegenavigation.cache.QueryCache cache,NewGaokaoPolicy policy) { this.policy=policy;this.mapper=mapper; this.pagination=pagination;this.cache=cache; }
    public PageResult<Map<String,Object>> search(SelectCondition query) {
        if (query.getScore()<0 || query.getScore()>750 || query.getScore_province()==null || query.getScore_province().trim().isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"请填写有效的省份和分数");
        if(!"3+1+2".equals(query.getExamMode()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"志愿导航仅支持3+1+2选科模式，不接受传统文理科或3+3查询");
        query.setScore_province(query.getScore_province().trim());
        int firstExamYear=policy.firstExamYear(query.getScore_province());
        if(query.getDataYear()!=null && (query.getDataYear()<firstExamYear || query.getDataYear()>2026))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"请选择该省3+1+2改革首年至2026年之间的录取年份");
        if(query.getSchool_level()!=null && !Arrays.asList("","全部","985","211","11","1","2","本科","专科","公办本科","民办本科").contains(query.getSchool_level()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"不支持的院校层次");
        int option=resolveSubjects(query);
        java.util.List<Object> identity=Arrays.asList("record-rules-v2",policy.version(),firstExamYear,query.getDataYear(),query.getScore_province(),option,query.getSchool_province(),query.getSchool_level(),query.getScore(),query.getSort(),query.getPageNum(),query.getPageSize());
        return cache.get("volunteer",identity,new com.fasterxml.jackson.core.type.TypeReference<PageResult<Map<String,Object>>>(){},java.time.Duration.ofMinutes(3),()->pagination.query(query, () -> {
            List<Map<String,Object>> rows=mapper.select(query,option,option<=6,firstExamYear);
            // JDBC drivers differ in column-label casing; keep the existing frontend contract stable.
            rows.forEach(row -> {
                Map<String,Object> normalized=new LinkedHashMap<>();
                row.forEach((key,value)->normalized.put(key.toLowerCase(Locale.ROOT),value));
                row.clear();row.putAll(normalized);
            });
            return rows;
        }));
    }
    private static int resolveSubjects(SelectCondition query){
        if(query.getFirstSubject()!=null||query.getSecondarySubjects()!=null){
            java.util.List<String> secondary=query.getSecondarySubjects();
            if(!Arrays.asList("物理","历史").contains(query.getFirstSubject())||secondary==null||secondary.size()!=2
                ||new java.util.HashSet<>(secondary).size()!=2||!Arrays.asList("化学","生物","政治","地理").containsAll(secondary))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"请选择物理或历史之一，并从化学、生物、政治、地理中选择两个不同科目");
            int option=subjectOption(query.getFirstSubject()+String.join("",secondary));
            if(query.getMajor()!=null&&!query.getMajor().trim().isEmpty()&&subjectOption(query.getMajor())!=option)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"选科字段不一致");
            return option;
        }
        // Compatibility: only complete, legal three-subject strings are accepted, never 文科/理科.
        return subjectOption(query.getMajor());
    }
    public static int subjectOption(String subjects) {
        if (subjects != null) {
            String[] combinations={"物化生","物化政","物化地","物生政","物生地","物地政","历化地","历化生","历化政","历生政","历生地","历地政"};
            String normalized=subjects.replace("物理","物").replace("化学","化").replace("生物","生").replace("政治","政").replace("地理","地").replace("历史","历").replaceAll("[\\s,+、]", "");
            for(int i=0;i<combinations.length;i++) {
                final String value=normalized;
                if(value.length()==3 && combinations[i].chars().allMatch(c -> value.indexOf(c)>=0)) return i+1;
            }
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"不支持的选科组合");
    }
}
