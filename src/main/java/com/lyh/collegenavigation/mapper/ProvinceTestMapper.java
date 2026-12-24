package com.lyh.collegenavigation.mapper;

import com.lyh.collegenavigation.entity.ProvinceTestNumb;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ProvinceTestMapper {
    //返回2024年各省考试数据

    @Select("select * from 2024_college_test_province_people")
    public List<ProvinceTestNumb> outdata();
}
