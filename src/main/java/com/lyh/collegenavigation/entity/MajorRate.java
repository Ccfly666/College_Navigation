package com.lyh.collegenavigation.entity;

public class MajorRate {
    private String name;
    private Float value;

    public MajorRate() {
    }

    public MajorRate(String name, Float value) {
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
    public Float getValue() {
        return value;
    }

    /**
     * 设置
     * @param value
     */
    public void setValue(Float value) {
        this.value = value;
    }

    public String toString() {
        return "MajorRate{name = " + name + ", value = " + value + "}";
    }
}
