package com.lyh.collegenavigation.mapper;

import com.lyh.collegenavigation.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface UserMapper {
     //查询所有用户数据
     @Select("select username,password,identify,status from user where username=#{username}")
     User credentials(String username);

     //用于注册用户时候的判断
     @Select("SELECT COUNT(*) FROM user WHERE username = #{username}")
     public int find_user(String username);

     //根据用户名 查询所有用户数据除了密码 用于wersocket  并且不是集合而是单个User
     @Select("select username,identify,money,sex,phone,email,src,time,status from user where username=#{username}")
     public User getchatuserdata(String username);

     @Update("UPDATE user SET sex=#{sex},phone=#{phone},email=#{email},src=#{src} WHERE username=#{username}")
     int updateProfile(@Param("username")String username,@Param("sex")String sex,@Param("phone")String phone,@Param("email")String email,@Param("src")String src);
}
