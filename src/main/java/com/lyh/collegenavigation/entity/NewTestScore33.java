package com.lyh.collegenavigation.entity;

import java.util.ArrayList;
import java.util.List;

public class NewTestScore33 {
    private List<String> year = new ArrayList<>();
    private List<String> province = new ArrayList<>();
    private List<Float> score0 = new ArrayList<>();
    private List<Float> score1 = new ArrayList<>();
    private List<Float> score2 = new ArrayList<>();
    private List<Float> score3 = new ArrayList<>();
    private List<Float>score4 = new ArrayList<>();

    public NewTestScore33() {
    }

    public NewTestScore33(List<String> year, List<String> province, List<Float> score0, List<Float> score1, List<Float> score2, List<Float> score3, List<Float> score4) {
        this.year = year;
        this.province = province;
        this.score0 = score0;
        this.score1 = score1;
        this.score2 = score2;
        this.score3 = score3;
        this.score4 = score4;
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

    /**
     * 获取
     * @return score2
     */
    public List<Float> getScore2() {
        return score2;
    }

    /**
     * 设置
     * @param score2
     */
    public void setScore2(List<Float> score2) {
        this.score2 = score2;
    }

    /**
     * 获取
     * @return score3
     */
    public List<Float> getScore3() {
        return score3;
    }

    /**
     * 设置
     * @param score3
     */
    public void setScore3(List<Float> score3) {
        this.score3 = score3;
    }

    /**
     * 获取
     * @return score4
     */
    public List<Float> getScore4() {
        return score4;
    }

    /**
     * 设置
     * @param score4
     */
    public void setScore4(List<Float> score4) {
        this.score4 = score4;
    }

    public String toString() {
        return "NewTestScore33{year = " + year + ", province = " + province + ", score0 = " + score0 + ", score1 = " + score1 + ", score2 = " + score2 + ", score3 = " + score3 + ", score4 = " + score4 + "}";
    }
}
