package com.lyh.collegenavigation.entity;
import com.lyh.collegenavigation.dto.PageRequest;

public class AdminGoodsOption extends PageRequest {
    private String type;
    private String category;
    private String findgoods;
    private  String sort;

    public AdminGoodsOption() {
    }

    public AdminGoodsOption(String type, String category, String findgoods, String sort) {
        this.type = type;
        this.category = category;
        this.findgoods = findgoods;
        this.sort = sort;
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
     * @return findgoods
     */
    public String getFindgoods() {
        return findgoods;
    }

    /**
     * 设置
     * @param findgoods
     */
    public void setFindgoods(String findgoods) {
        this.findgoods = findgoods;
    }

    /**
     * 获取
     * @return sort
     */
    public String getSort() {
        return sort;
    }

    /**
     * 设置
     * @param sort
     */
    public void setSort(String sort) {
        this.sort = sort;
    }

    public String toString() {
        return "AdminGoodsOption{type = " + type + ", category = " + category + ", findgoods = " + findgoods + ", sort = " + sort + "}";
    }
}
