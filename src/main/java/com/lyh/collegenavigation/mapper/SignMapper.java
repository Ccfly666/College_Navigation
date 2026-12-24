package com.lyh.collegenavigation.mapper;

import com.lyh.collegenavigation.entity.User;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SignMapper {
    @Insert("INSERT INTO `user` (`username`, `password`, `v`,`money`,`chance`,`identify`,`sex`,`phone`,`email`,`src`,`time`) VALUES (#{username}, #{password}, 0, 0, 5,#{identify},#{sex},#{phone},#{email},'icon (1)',#{time})")
    public int sign_user(@Param("username") String username, @Param("password") String password,@Param("identify") String identify,@Param("sex") String sex,@Param("phone") String phone ,@Param("email") String email ,@Param("time") String time );
}
