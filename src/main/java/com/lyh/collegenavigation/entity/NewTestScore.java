package com.lyh.collegenavigation.entity;

public class NewTestScore {
    private String year;
    private String province;
    private Float score;

    public NewTestScore() {
    }

    public NewTestScore(String year, String province, Float score) {
        this.year = year;
        this.province = province;
        this.score = score;
    }

    /**
     * 获取
     * @return year
     */
    public String getYear() {
        return year;
    }

    /**
     * 设置
     * @param year
     */
    public void setYear(String year) {
        this.year = year;
    }

    /**
     * 获取
     * @return province
     */
    public String getProvince() {
        return province;
    }

    /**
     * 设置
     * @param province
     */
    public void setProvince(String province) {
        this.province = province;
    }

    /**
     * 获取
     * @return score
     */
    public Float getScore() {
        return score;
    }

    /**
     * 设置
     * @param score
     */
    public void setScore(Float score) {
        this.score = score;
    }

    public String toString() {
        return "NewTestScore{year = " + year + ", province = " + province + ", score = " + score + "}";
    }
}
