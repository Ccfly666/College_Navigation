package com.lyh.collegenavigation.entity;

import java.time.LocalDateTime;

public class ShopCarItem {
    private int id;
    private String productName; // 商品名
    private int quantity;       // 件数
    private String owner;       // 拥有者
    private String type;        // 类型
    private LocalDateTime time; // 存入时间

    public ShopCarItem() {
    }

    public ShopCarItem(int id, String productName, int quantity, String owner, String type, LocalDateTime time) {
        this.id = id;
        this.productName = productName;
        this.quantity = quantity;
        this.owner = owner;
        this.type = type;
        this.time = time;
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
     * @return productName
     */
    public String getProductName() {
        return productName;
    }

    /**
     * 设置
     * @param productName
     */
    public void setProductName(String productName) {
        this.productName = productName;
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

    /**
     * 获取
     * @return owner
     */
    public String getOwner() {
        return owner;
    }

    /**
     * 设置
     * @param owner
     */
    public void setOwner(String owner) {
        this.owner = owner;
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
     * @return time
     */
    public LocalDateTime getTime() {
        return time;
    }

    /**
     * 设置
     * @param time
     */
    public void setTime(LocalDateTime time) {
        this.time = time;
    }

    public String toString() {
        return "ShopCarItem{id = " + id + ", productName = " + productName + ", quantity = " + quantity + ", owner = " + owner + ", type = " + type + ", time = " + time + "}";
    }

    // Getters and Setters
}