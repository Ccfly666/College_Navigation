package com.lyh.collegenavigation.mapper;

import com.lyh.collegenavigation.entity.OldTestScore;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface OldTestScoreMapper {
    @Select("select * from oldtestscore")
    public List<OldTestScore> outdata();
}
