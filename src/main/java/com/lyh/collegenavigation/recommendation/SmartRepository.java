package com.lyh.collegenavigation.recommendation;
import static com.lyh.collegenavigation.recommendation.SmartTypes.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class SmartRepository {
 public final JdbcTemplate db;
 public SmartRepository(JdbcTemplate db){this.db=db;}
 public JdbcTemplate jdbc(){return db;}
 private static final String BASE="SELECT a.*,s.school_name,s.school_province,sr.province_name school_region,p.city,p.ownership,p.education_level,p.is_985,p.is_211,p.is_double_first_class,sm.admission_name,m.major_name,mi.category,mi.interest_codes FROM gaokao_admission a JOIN school s ON s.id=a.school_id LEFT JOIN province sr ON sr.id=s.school_province JOIN school_major sm ON sm.id=a.school_major_id JOIN major m ON m.id=a.major_id LEFT JOIN gaokao_school_profile p ON p.school_id=s.id LEFT JOIN major_interest_mapping mi ON mi.major_id=m.id ";
 public List<Candidate> candidates(Profile p,boolean window){
  return candidates(p,window,Collections.emptyList());
 }
 public List<Candidate> candidates(Profile p,boolean window,List<Long> extraIds){
  List<Object> args=new ArrayList<>(Arrays.asList(p.province,"物理".equals(p.firstSubject)?"PHYSICS":"HISTORY"));
  String range="";
  if(window){args.add(p.score-35);args.add(p.score+15);range="AND (a.min_score BETWEEN ? AND ?";
   if(!extraIds.isEmpty()){range+=" OR a.id IN ("+String.join(",",Collections.nCopies(extraIds.size(),"?"))+")";args.addAll(extraIds);}range+=") ";}
  return db.query(BASE+"JOIN province pv ON pv.id=a.province_id WHERE a.data_year=2025 AND pv.province_name=? AND a.admission_track=? "+range+"ORDER BY a.id",
   (rs,n)->{Candidate c=new Candidate();c.id=rs.getLong("id");c.identity=rs.getString("record_key");c.schoolId=rs.getLong("school_id");c.majorId=rs.getLong("major_id");c.relationId=rs.getLong("school_major_id");
    c.school=rs.getString("school_name");c.major=rs.getString("admission_name");c.standardMajor=rs.getString("major_name");c.province=rs.getString("school_region");c.city=rs.getString("city");c.ownership=rs.getString("ownership");c.category=rs.getString("category");c.interestCodes=rs.getString("interest_codes");
    c.track=rs.getString("admission_track");c.year=rs.getInt("data_year");c.minScore=rs.getInt("min_score");if(rs.wasNull())c.minScore=-1;c.mask=rs.getInt("subject_mask");
    c.minRank=(Integer)rs.getObject("min_rank");c.batch=rs.getString("batch");c.group=rs.getString("major_group");c.requirement=rs.getString("subject_requirement");c.source=rs.getString("source_url");c.dataset=rs.getString("dataset_version");
    if(rs.getBoolean("is_985"))c.tags.add("985");if(rs.getBoolean("is_211"))c.tags.add("211");if(rs.getBoolean("is_double_first_class"))c.tags.add("双一流");
    String education=rs.getString("education_level");if(education!=null)c.tags.add(education);
    return c;},args.toArray());
 }
 public Map<String,Object> catalog(){
  Map<String,Object> out=new LinkedHashMap<>();
  out.put("schools",db.queryForList("SELECT DISTINCT s.id,s.school_name name,p.city,s.school_province province FROM school s JOIN gaokao_admission a ON a.school_id=s.id AND a.data_year=2025 LEFT JOIN gaokao_school_profile p ON p.school_id=s.id ORDER BY s.school_name"));
  out.put("majors",db.queryForList("SELECT DISTINCT m.id,m.major_name name,mi.category FROM major m JOIN gaokao_admission a ON a.major_id=m.id AND a.data_year=2025 LEFT JOIN major_interest_mapping mi ON mi.major_id=m.id ORDER BY m.major_name"));
  out.put("categories",db.queryForList("SELECT DISTINCT category FROM major_interest_mapping WHERE category IS NOT NULL ORDER BY category",String.class));
  out.put("cities",db.queryForList("SELECT DISTINCT city FROM gaokao_school_profile WHERE city IS NOT NULL ORDER BY city",String.class));
  out.put("provinces",db.queryForList("SELECT province_name FROM province ORDER BY id",String.class));
  out.put("coverage",db.queryForList("SELECT pv.province_name,a.admission_track,COUNT(*) records,COUNT(DISTINCT a.school_id) schools,MIN(a.min_score) min_score,MAX(a.min_score) max_score FROM gaokao_admission a JOIN province pv ON pv.id=a.province_id WHERE data_year=2025 GROUP BY pv.province_name,a.admission_track"));
  out.put("total",db.queryForMap("SELECT COUNT(*) records,COUNT(DISTINCT school_id) schools FROM gaokao_admission WHERE data_year=2025"));
  return out;
 }
}
