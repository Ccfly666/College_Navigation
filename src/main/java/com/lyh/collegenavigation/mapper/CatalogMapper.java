package com.lyh.collegenavigation.mapper;
import org.apache.ibatis.annotations.*;
import java.util.*;
@Mapper
public interface CatalogMapper {
 @Select("<script>SELECT id,sku,name,money,sold,resource,src,type,category,version FROM goods WHERE active=1 <if test='type!=null'>AND type=#{type}</if><if test='flag==1 and name!=null'> AND name LIKE CONCAT('%',#{name},'%')</if><if test='flag==2 and category!=null'> AND category=#{category}</if> ORDER BY id</script>")
 List<Map<String,Object>> products(@Param("type")String type,@Param("flag")int flag,@Param("name")String name,@Param("category")String category);
 @Select("SELECT id,sku,name,money,sold,resource,src,type,category,version FROM goods WHERE id=#{id} AND active=1")
 Map<String,Object> product(int id);
 @Select("SELECT id,school_name,school_level,school_province,school_icon FROM school ORDER BY id")
 List<Map<String,Object>> schools();
 @Select("SELECT id,major_name,type FROM major ORDER BY id")
 List<Map<String,Object>> majors();
}
