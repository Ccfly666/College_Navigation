package com.lyh.collegenavigation.mapper;

import com.lyh.collegenavigation.entity.Book;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface BookDataGetMapper {
    @Select("SELECT * FROM book_data WHERE category = #{category} ORDER BY id ASC")
    public List<Book> getbookbycategory(String category);

    @Select("SELECT * FROM book_data WHERE name LIKE CONCAT('%', #{name}, '%') ORDER BY id ASC")
    public List<Book> getBookByName(String name);
    @Select("SELECT * FROM book_data ORDER BY id ASC")
    public List<Book> getBookAll();

    @Select("SELECT * FROM class_data WHERE category = #{category} ORDER BY id ASC")
    public List<Book> getclassbycategory(String category);

    @Select("SELECT * FROM class_data WHERE name LIKE CONCAT('%', #{name}, '%') ORDER BY id ASC")
    public List<Book> getClassByName(String name);
    @Select("SELECT * FROM class_data ORDER BY id ASC")
    public List<Book> getClassAll();
}
