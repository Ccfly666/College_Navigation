package com.lyh.collegenavigation.mapper;

import com.lyh.collegenavigation.entity.MajorRate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface MajorCanSelectRateMapper {
    @Select("select * from major_can_select_rate")
    public List<MajorRate> outdata();
}
