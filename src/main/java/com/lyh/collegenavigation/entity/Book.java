package com.lyh.collegenavigation.entity;
import com.lyh.collegenavigation.dto.PageRequest;

public class Book extends PageRequest {
    //id	书名	已售	库存	金额	img名称	类别 前端用于区别是名字查询还是类别查询的参数 1名字 2类别
    private int id;
    private String name;
    private String sold;
    private int resource;
    private Float money;
    private  String src;
    private String category;

    private int flag;


    public Book() {
    }

    public Book(int id, String name, String sold, int resource, Float money, String src, String category, int flag) {
        this.id = id;
        this.name = name;
        this.sold = sold;
        this.resource = resource;
        this.money = money;
        this.src = src;
        this.category = category;
        this.flag = flag;
    }

    /**
     * 获取
     * @return id
     */
    public int getId() {
        return id;
    }

    /**
     * 设置
     * @param id
     */
    public void setId(int id) {
        this.id = id;
    }

    /**
     * 获取
     * @return name
     */
    public String getName() {
        return name;
    }

    /**
     * 设置
     * @param name
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * 获取
     * @return sold
     */
    public String getSold() {
        return sold;
    }

    /**
     * 设置
     * @param sold
     */
    public void setSold(String sold) {
        this.sold = sold;
    }

    /**
     * 获取
     * @return resource
     */
    public int getResource() {
        return resource;
    }

    /**
     * 设置
     * @param resource
     */
    public void setResource(int resource) {
        this.resource = resource;
    }

    /**
     * 获取
     * @return money
     */
    public Float getMoney() {
        return money;
    }

    /**
     * 设置
     * @param money
     */
    public void setMoney(Float money) {
        this.money = money;
    }

    /**
     * 获取
     * @return src
     */
    public String getSrc() {
        return src;
    }

    /**
     * 设置
     * @param src
     */
    public void setSrc(String src) {
        this.src = src;
    }

    /**
     * 获取
     * @return category
     */
    public String getCategory() {
        return category;
    }

    /**
     * 设置
     * @param category
     */
    public void setCategory(String category) {
        this.category = category;
    }

    /**
     * 获取
     * @return flag
     */
    public int getFlag() {
        return flag;
    }

    /**
     * 设置
     * @param flag
     */
    public void setFlag(int flag) {
        this.flag = flag;
    }

    public String toString() {
        return "Book{id = " + id + ", name = " + name + ", sold = " + sold + ", resource = " + resource + ", money = " + money + ", src = " + src + ", category = " + category + ", flag = " + flag + "}";
    }
}
