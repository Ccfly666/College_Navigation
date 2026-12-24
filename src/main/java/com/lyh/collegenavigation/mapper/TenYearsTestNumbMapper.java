package com.lyh.collegenavigation.mapper;

import com.lyh.collegenavigation.entity.TenYearsTestNumb;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;
@Mapper

public interface TenYearsTestNumbMapper {
        //返回2024年各省考试数据
        @Select("select * from 2014_2024YearsTestNumb")
        public List<TenYearsTestNumb> outdata();

}
