package com.lyh.collegenavigation.mapper;

import com.lyh.collegenavigation.entity.UserComment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface GetCommentMapper {
     @Select("SELECT * FROM user_comment WHERE major = #{major} ORDER BY good DESC, id DESC")
     List<UserComment> getCommentsByMajor(@Param("major") String major);
     @Select("SELECT COUNT(*) FROM user_comment WHERE emotion = 0 AND major = #{major}")
     public int getBadCommentNumByMajor(@Param("major") String major);
     @Select("SELECT COUNT(*) FROM user_comment WHERE emotion = 1 AND major = #{major}")
     public int getGoodCommentNumByMajor(@Param("major") String major);
     @Select("SELECT COUNT(*) FROM user_comment WHERE emotion = 2 AND major = #{major}")
     public  int getNatureCommentNumByMajor(@Param("major") String major);

}