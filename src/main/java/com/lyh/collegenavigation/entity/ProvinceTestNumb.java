package com.lyh.collegenavigation.entity;

public class ProvinceTestNumb {
    private String name;
    private float value;

    public ProvinceTestNumb() {
    }

    public ProvinceTestNumb(String name, float value) {
        this.name = name;
        this.value = value;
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
     * @return value
     */
    public float getValue() {
        return value;
    }

    /**
     * 设置
     * @param value
     */
    public void setValue(float value) {
        this.value = value;
    }

    public String toString() {
        return "Province{name = " + name + ", value = " + value + "}";
    }
}
