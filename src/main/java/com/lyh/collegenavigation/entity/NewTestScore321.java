package com.lyh.collegenavigation.entity;

import java.util.ArrayList;
import java.util.List;

public class NewTestScore321 {
    private List<String> year = new ArrayList<>();
    private List<String> province = new ArrayList<>();
    private List<Float> score0 = new ArrayList<>();
    private List<Float> score1 = new ArrayList<>();

    public NewTestScore321() {
    }

    public NewTestScore321(List<String> year, List<String> province, List<Float> score0, List<Float> score1) {
        this.year = year;
        this.province = province;
        this.score0 = score0;
        this.score1 = score1;
    }

    /**
     * 获取
     * @return year
     */
    public List<String> getYear() {
        return year;
    }

    /**
     * 设置
     * @param year
     */
    public void setYear(List<String> year) {
        this.year = year;
    }

    /**
     * 获取
     * @return province
     */
    public List<String> getProvince() {
        return province;
    }

    /**
     * 设置
     * @param province
     */
    public void setProvince(List<String> province) {
        this.province = province;
    }

    /**
     * 获取
     * @return score0
     */
    public List<Float> getScore0() {
        return score0;
    }

    /**
     * 设置
     * @param score0
     */
    public void setScore0(List<Float> score0) {
        this.score0 = score0;
    }

    /**
     * 获取
     * @return score1
     */
    public List<Float> getScore1() {
        return score1;
    }

    /**
     * 设置
     * @param score1
     */
    public void setScore1(List<Float> score1) {
        this.score1 = score1;
    }

    public String toString() {
        return "NewTestScore321{year = " + year + ", province = " + province + ", score0 = " + score0 + ", score1 = " + score1 + "}";
    }
}
