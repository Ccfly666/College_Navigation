package com.lyh.collegenavigation.mapper;

import com.lyh.collegenavigation.entity.Goods;
import com.lyh.collegenavigation.entity.ShopCarItem;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import java.util.List;

@Mapper
public interface ShopCarMapper {


    @Insert("INSERT INTO shopcar(product_name, quantity, owner, type, time) VALUES(#{productName}, #{quantity}, #{owner}, #{type}, #{time})")
    void insertShopCarItem(ShopCarItem shopCarItem);

    //g是商品  表 s是购物车表

    @Select("SELECT g.id, g.name, g.money, g.src, g.category, s.quantity ,g.type " +
            "FROM shopcar s JOIN goods g ON s.product_name = g.name WHERE s.owner = #{owner}")
    List<Goods> findShopCarItemsByOwner(@Param("owner") String owner);
}