package com.lyh.collegenavigation.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;


@Mapper
public interface UserCommentMapper {
    @Insert("INSERT INTO `user_comment` "
            + "(`username`, `identify`, `comment`, `emotion`, `good`, `bad`, `time`, `src`, `major`) "
            + "VALUES (#{username}, #{identify}, #{comment}, #{emotion}, #{good}, #{bad}, #{time}, #{src}, #{major})")
    public void insertUserComment(
            @Param("username") String username,
            @Param("identify") String identify,
            @Param("comment") String comment,
            @Param("emotion") Integer emotion,
            @Param("good") Integer good,
            @Param("bad") Integer bad,
            @Param("time") String time,
            @Param("src") String src,
            @Param("major") String major
    );
}
