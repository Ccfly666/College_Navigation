package com.lyh.collegenavigation.mapper;
import com.lyh.collegenavigation.dto.SelectCondition;
import org.apache.ibatis.annotations.*;
import java.util.List;
import java.util.Map;
@Mapper
public interface VolunteerMapper {
    @SelectProvider(type = VolunteerSql.class, method = "select")
    List<Map<String,Object>> select(@Param("q") com.lyh.collegenavigation.dto.SelectCondition query,
                                   @Param("option") int option, @Param("physics") boolean physics,@Param("firstExamYear") int firstExamYear);
    @SelectProvider(type = VolunteerSql.class, method = "count")
    long select_COUNT(@Param("q") com.lyh.collegenavigation.dto.SelectCondition query,
                      @Param("option") int option, @Param("physics") boolean physics,@Param("firstExamYear") int firstExamYear);
}
