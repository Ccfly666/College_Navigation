package com.lyh.collegenavigation.entity;

public class OldTestScore {
    private String year;
    private String province;
    private int science1;
    private int science2;
    private int liberal1;
    private int liberal2;

    public OldTestScore() {
    }

    public OldTestScore(String year, String province, int science1, int science2, int liberal1, int liberal2) {
        this.year = year;
        this.province = province;
        this.science1 = science1;
        this.science2 = science2;
        this.liberal1 = liberal1;
        this.liberal2 = liberal2;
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
     * @return science1
     */
    public int getScience1() {
        return science1;
    }

    /**
     * 设置
     * @param science1
     */
    public void setScience1(int science1) {
        this.science1 = science1;
    }

    /**
     * 获取
     * @return science2
     */
    public int getScience2() {
        return science2;
    }

    /**
     * 设置
     * @param science2
     */
    public void setScience2(int science2) {
        this.science2 = science2;
    }

    /**
     * 获取
     * @return liberal1
     */
    public int getLiberal1() {
        return liberal1;
    }

    /**
     * 设置
     * @param liberal1
     */
    public void setLiberal1(int liberal1) {
        this.liberal1 = liberal1;
    }

    /**
     * 获取
     * @return liberal2
     */
    public int getLiberal2() {
        return liberal2;
    }

    /**
     * 设置
     * @param liberal2
     */
    public void setLiberal2(int liberal2) {
        this.liberal2 = liberal2;
    }

    public String toString() {
        return "OldTestScore{year = " + year + ", province = " + province + ", science1 = " + science1 + ", science2 = " + science2 + ", liberal1 = " + liberal1 + ", liberal2 = " + liberal2 + "}";
    }
}
