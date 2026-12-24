package com.lyh.collegenavigation.mapper;

import com.lyh.collegenavigation.entity.NewTestScore;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface NewTestScore321Mapper {
    @Select("select * from newtest_score321")
    public List<NewTestScore> outdata();
}