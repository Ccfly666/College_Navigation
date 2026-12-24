import com.lyh.collegenavigation.dto.SelectCondition;
import com.lyh.collegenavigation.mapper.VolunteerSql;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
/** Offline rendering of the actual provider, not a handwritten substitute SQL. */
public class SqlPerformanceDump {
 public static void main(String[] args)throws Exception {
  Path out=Paths.get(args[0]);Files.createDirectories(out);
  emit(out,"year_asc","河北",2025,1,600,"全部","scoreAsc",2021);
  emit(out,"year_default","河北",2026,1,600,"全部","default",2021);
  emit(out,"all_years","河北",null,1,600,"全部","scoreAsc",2021);
  emit(out,"region","河北",2025,1,650,"江苏","scoreAsc",2021);
  emit(out,"deep","贵州",2025,1,650,"全部","scoreAsc",2024);
  emit(out,"history","河北",2025,7,600,"全部","scoreDesc",2021);
 }
 static void emit(Path out,String name,String province,Integer year,int option,int score,String region,String sort,int first)throws Exception {
  SelectCondition q=new SelectCondition();q.setScore_province(province);q.setDataYear(year);q.setScore(score);q.setSchool_province(region);q.setSchool_level("全部");q.setSort(sort);
  Map<String,Object> p=new HashMap<>();p.put("q",q);p.put("option",option);p.put("physics",option<=6);p.put("firstExamYear",first);
  Files.write(out.resolve(name+".sql"),new VolunteerSql().select(p).getBytes(StandardCharsets.UTF_8));
  try {String count=(String)VolunteerSql.class.getMethod("count",Map.class).invoke(new VolunteerSql(),p);Files.write(out.resolve(name+"_count.sql"),count.getBytes(StandardCharsets.UTF_8));}catch(NoSuchMethodException beforeVersion) { /* baseline provider has no custom count */ }
 }
}
