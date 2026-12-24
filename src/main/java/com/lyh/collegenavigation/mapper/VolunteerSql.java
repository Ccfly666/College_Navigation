package com.lyh.collegenavigation.mapper;
import com.lyh.collegenavigation.dto.SelectCondition;
import java.util.Map;
public class VolunteerSql {
    private static final String SCHOOL_TIER_ORDER =
        "CASE " +
        "WHEN is_985=TRUE OR (data_origin='legacy' AND school_level=985) THEN 1 " +
        "WHEN is_211=TRUE OR (data_origin='legacy' AND school_level=211) THEN 2 " +
        "WHEN is_double_first_class=TRUE OR (data_origin='legacy' AND school_level=11) THEN 3 " +
        "WHEN (education_level='本科' OR (data_origin='legacy' AND school_level IN (1,2))) " +
        "AND school_type1='公办' THEN 4 " +
        "WHEN education_level='本科' OR (data_origin='legacy' AND school_level IN (1,2)) THEN 5 " +
        "WHEN education_level='专科' OR (data_origin='legacy' AND school_level=3) THEN 6 " +
        "ELSE 7 END, min_score DESC, admission_id ASC";

    public String select(Map<String,Object> parameters) {
        int option = (Integer) parameters.get("option");
        if (option < 1 || option > 12) throw new IllegalArgumentException("Invalid subject combination");
        boolean physics = (Boolean) parameters.get("physics");
        SelectCondition q = (SelectCondition) parameters.get("q");
        String track = physics ? "'PHYSICS'" : "'HISTORY'";
        StringBuilder legacy = new StringBuilder("SELECT r.id AS admission_id,r.school_id,r.major_id,r.province_id,r.data_year,r.admission_track,r.min_score," +
            "r.since_minscore,r.since_minrank,r.literature_minscore,r.literature_minrank," +
            "s.school_name,s.school_level,s.school_province,s.school_icon,s.school_rank,s.school_type1,s.school_type2,m.major_name,p.province_name," +
            "NULL AS relation_id,NULL AS min_rank,NULL AS batch,NULL AS major_group,NULL AS subject_requirement,NULL AS major_note,NULL AS source_url," +
            "NULL AS education_level,NULL AS is_985,NULL AS is_211,NULL AS is_double_first_class,'legacy' AS data_origin " +
            "FROM school_to_province_score r JOIN school s ON r.school_id=s.id JOIN major m ON r.major_id=m.id JOIN province p ON r.province_id=p.id " +
            "WHERE p.province_name=#{q.score_province} AND r.data_year>=#{firstExamYear} " +
            "AND EXISTS(SELECT 1 FROM major_range mr WHERE mr.id=r.major_id AND mr.option"+option+"=1) ");
        StringBuilder current = new StringBuilder("SELECT (1000000000+r.id) AS admission_id,r.school_id,r.major_id,r.province_id,r.data_year,r.admission_track,r.min_score," +
            "CASE WHEN r.admission_track='PHYSICS' THEN r.min_score ELSE 0 END AS since_minscore," +
            "CASE WHEN r.admission_track='PHYSICS' THEN r.min_rank ELSE NULL END AS since_minrank," +
            "CASE WHEN r.admission_track='HISTORY' THEN r.min_score ELSE 0 END AS literature_minscore," +
            "CASE WHEN r.admission_track='HISTORY' THEN r.min_rank ELSE NULL END AS literature_minrank," +
            "s.school_name,s.school_level,s.school_province,s.school_icon,s.school_rank,sp.ownership AS school_type1,s.school_type2,sm.admission_name AS major_name,p.province_name," +
            "r.school_major_id AS relation_id,r.min_rank,r.batch,r.major_group,r.subject_requirement,sm.notes AS major_note,r.source_url," +
            "sp.education_level,sp.is_985,sp.is_211,sp.is_double_first_class,'verified_312' AS data_origin " +
            "FROM gaokao_admission r JOIN school_major sm ON sm.id=r.school_major_id AND sm.school_id=r.school_id AND sm.major_id=r.major_id " +
            "JOIN school s ON s.id=r.school_id JOIN major m ON m.id=r.major_id JOIN province p ON p.id=r.province_id " +
            "JOIN gaokao_school_profile sp ON sp.school_id=s.id " +
            "WHERE p.province_name=#{q.score_province} AND r.data_year>=#{firstExamYear} AND MOD(FLOOR(r.subject_mask / "+(1<<(option-1))+"),2)=1 ");
        for (StringBuilder sql : new StringBuilder[]{legacy,current}) {
            sql.append("AND r.admission_track=").append(track).append(" AND r.min_score<(#{q.score}+20) ");
            if(q.getDataYear()!=null)sql.append("AND r.data_year=#{q.dataYear} ");
            if(present(q.getSchool_province()))sql.append("AND s.school_province IN(SELECT CAST(id AS CHAR) FROM province WHERE province_name=#{q.school_province}) ");
        }
        if(present(q.getSchool_level())) {
            String level=q.getSchool_level();
            if(java.util.Arrays.asList("985","211","11","1","2").contains(level))legacy.append("AND s.school_level=#{q.school_level} ");
            else legacy.append("AND 1=0 ");
            if("985".equals(level))current.append("AND sp.is_985=1 ");
            else if("211".equals(level))current.append("AND sp.is_211=1 ");
            else if("11".equals(level))current.append("AND sp.is_double_first_class=1 ");
            else if("本科".equals(level)||"专科".equals(level))current.append("AND sp.education_level=#{q.school_level} ");
            else if("公办本科".equals(level))current.append("AND sp.education_level='本科' AND sp.ownership='公办' ");
            else if("民办本科".equals(level))current.append("AND sp.education_level='本科' AND sp.ownership='民办' ");
            else current.append("AND 1=0 ");
        }
        String sort = q.getSort();
        String orderBy = sort == null || sort.isEmpty() || "default".equals(sort)
            ? SCHOOL_TIER_ORDER
            : "scoreDesc".equals(sort) ? "min_score DESC, admission_id DESC" : "min_score ASC, admission_id ASC";
        return "SELECT * FROM ("+legacy+" UNION ALL "+current+") admissions ORDER BY "+orderBy;
    }
    /** PageHelper's custom count: retain every JOIN/filter, avoid materializing the UNION payload. */
    public String count(Map<String,Object> parameters) {
        String select = select(parameters);
        String union = select.substring("SELECT * FROM (".length(), select.lastIndexOf(") admissions ORDER BY "));
        String[] branches = union.split(" UNION ALL ", -1);
        if (branches.length != 2) throw new IllegalStateException("Expected two admission sources");
        return "SELECT (SELECT COUNT(*)" + branches[0].substring(branches[0].indexOf(" FROM ")) +
               ") + (SELECT COUNT(*)" + branches[1].substring(branches[1].indexOf(" FROM ")) + ") AS total";
    }
    private static boolean present(String s){return s!=null&&!s.isEmpty()&&!"全部".equals(s);}
}
