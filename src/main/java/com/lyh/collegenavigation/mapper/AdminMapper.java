package com.lyh.collegenavigation.mapper;

import com.lyh.collegenavigation.common.*;
import com.lyh.collegenavigation.dto.*;
import com.lyh.collegenavigation.entity.*;
import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Map;

@Mapper
public interface AdminMapper {
    @Select("<script>" +
            "SELECT username,money,identify,sex,phone,email,status,src,time FROM user" +
            "<where>" +
            "<if test='params.identify != null and params.identify != \"全部\"'>" +
            " AND identify = #{params.identify}" +
            "</if>" +
            "<if test='params.status != null and params.status != \"全部\"'>" +
            "<choose><when test='params.status == \"注销\" or params.status == \"已注销\"'> AND status IN('注销','已注销')</when>" +
            "<otherwise> AND status = #{params.status}</otherwise></choose>" +
            "</if>" +
            "<if test='params.findusername != null and params.findusername != \"\"'>" +
            " AND username LIKE CONCAT('%', #{params.findusername}, '%')" +
            "</if>" +
            "</where>" +
            // 根据sort参数添加ORDER BY子句
            "<choose>" +
            "<when test='params.sort == \"按注册时间升序排序\"'>" +
            " ORDER BY time ASC, username ASC" +
            "</when>" +
            "<when test='params.sort == \"按注册时间降序排序\"'>" +
            " ORDER BY time DESC, username ASC" +
            "</when>" +
            // 默认情况不添加ORDER BY子句
            "<otherwise> ORDER BY username ASC</otherwise>" + "</choose>" +
            "</script>")
    List<User> findUsersByConditions(@Param("params") AdminUserOption params);


    @Select("<script>" +
            "SELECT * FROM user_comment" + // 假设表名为comments
            "<where>" +
            "<if test='params.emotion != null and params.emotion != \"全部\"'>" +
            " AND emotion = #{params.emotion}" +
            "</if>" +
            "<if test='params.range != null and params.range != \"全部\"'>" +
            " AND major= #{params.range}" +
            "</if>" +
            "<if test='params.findcomment != null and params.findcomment != \"\"'>" +
            " AND id LIKE CONCAT('%', #{params.findcomment}, '%')" +
            "</if>" +
            "</where>" +
            // 根据sort参数添加ORDER BY子句
            "<choose>" +
            "<when test='params.sort == \"按发布时间升序排序\"'>" +
            " ORDER BY time ASC, id ASC" +
            "</when>" +
            "<when test='params.sort == \"按发布时间降序排序\"'>" +
            " ORDER BY time DESC, id ASC" +
            "</when>" +
            // 默认情况不添加ORDER BY子句
            "<otherwise> ORDER BY id ASC</otherwise>" + "</choose>" +
            "</script>")
    List<UserComment> findCommentsByConditions(@Param("params") AdminCommentOption params);


    @Select("<script>" +
            "SELECT * FROM goods" +
            "<where> active=1 " +
            "<if test='params.type != null and params.type != \"全部\"'>" +
            " AND type = #{params.type}" +
            "</if>" +
            "<if test='params.category != null and params.category != \"全部\"'>" +
            " AND category = #{params.category}" +
            "</if>" +
            "<if test='params.findgoods != null and params.findgoods != \"\"'>" +
            " AND (name LIKE CONCAT('%', #{params.findgoods}, '%') OR src LIKE CONCAT('%', #{params.findgoods}, '%'))" +
            "</if>" +
            "</where>" +
            "<choose>" +
            "<when test='params.sort == \"按价格升序排序\"'>" +
            " ORDER BY money ASC, id ASC" +
            "</when>" +
            "<when test='params.sort == \"按价格降序排序\"'>" +
            " ORDER BY money DESC, id ASC" +
            "</when>" +
            // 默认情况不添加ORDER BY子句
            "<otherwise> ORDER BY id ASC</otherwise>" + "</choose>" +
            "</script>")
    List<Goods> findGoodsByConditions(@Param("params") AdminGoodsOption params);

    /*
    @return 影响的行数，通常1表示删除成功，0表示没有找到匹配的记录。
       */
    @Update("UPDATE user SET status='已注销' WHERE username = #{username}")
    int deleteByUsername(@Param("username") String username);


    /*
    @return 影响的行数，通常1表示删除成功，0表示没有找到匹配的记录。
       */
    @Delete("DELETE FROM user_comment WHERE id = #{id}")
    int deleteCommentById(@Param("id") long id);

    @Delete("<script>DELETE FROM user_comment WHERE id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int deleteCommentsByIds(@Param("ids") List<Long> ids);

    @Delete("DELETE FROM goods WHERE name = #{goodsname}")
    int deleteByGoods(@Param("goodsname") String goodsname);


    @Insert("INSERT INTO user(username, password, v, money, chance, identify, sex, phone, email, src, time, status) " +
            "VALUES(#{username}, #{password}, 0, #{money}, 5, #{identify}, #{sex}, #{phone}, #{email}, #{src}, NOW(), #{status})")
    int insertUser(User user);

    @Insert("INSERT INTO goods(name, money, src, sold, resource, type, category) " +
            "VALUES(#{name}, #{money}, #{src}, #{sold}, #{resource}, #{type}, #{category})")
    int insertGoods(Goods goods);


    @Update("UPDATE user SET username=#{newusername}, identify=#{identify}, sex=#{sex}, phone=#{phone}, email=#{email} WHERE username=#{oldusername}")
    int updateUserByUsername(Map<String, Object> params);

    @Update("UPDATE user_comment SET emotion=#{emotion}, major=#{major} WHERE id=#{id}")
    int updateCommentById(Map<String, Object> params);

    @Update("UPDATE goods SET name=#{goodsname}, money=#{money}, resource=#{resource}, type=#{type}, category=#{category} WHERE id=#{id}")
    int updateGoodsById(Map<String, Object> params);
}
