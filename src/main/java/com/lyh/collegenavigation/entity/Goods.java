package com.lyh.collegenavigation.entity;

public class Goods {
    private String sku;private int version;private int active;
    public String getSku(){return sku;} public void setSku(String value){sku=value;}
    public int getVersion(){return version;} public void setVersion(int value){version=value;}
    public int getActive(){return active;} public void setActive(int value){active=value;}

    private int id;
    private String name;     // 商品名
    private float money;     // 单价
    private String src;      // 图片路径
    private int sold;
    private int resource;
    private String type; //类别
    private String category; // 范畴
    private int quantity;    // 件数


    public Goods() {
    }

    public Goods(int id, String name, float money, String src, int sold, int resource, String type, String category, int quantity) {
        this.id = id;
        this.name = name;
        this.money = money;
        this.src = src;
        this.sold = sold;
        this.resource = resource;
        this.type = type;
        this.category = category;
        this.quantity = quantity;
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
     * @return money
     */
    public float getMoney() {
        return money;
    }

    /**
     * 设置
     * @param money
     */
    public void setMoney(float money) {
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
     * @return sold
     */
    public int getSold() {
        return sold;
    }

    /**
     * 设置
     * @param sold
     */
    public void setSold(int sold) {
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
     * @return type
     */
    public String getType() {
        return type;
    }

    /**
     * 设置
     * @param type
     */
    public void setType(String type) {
        this.type = type;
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
     * @return quantity
     */
    public int getQuantity() {
        return quantity;
    }

    /**
     * 设置
     * @param quantity
     */
    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public String toString() {
        return "Goods{id = " + id + ", name = " + name + ", money = " + money + ", src = " + src + ", sold = " + sold + ", resource = " + resource + ", type = " + type + ", category = " + category + ", quantity = " + quantity + "}";
    }
}
