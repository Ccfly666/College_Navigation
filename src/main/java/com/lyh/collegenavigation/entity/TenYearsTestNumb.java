package com.lyh.collegenavigation.entity;

public class TenYearsTestNumb {
    private String year;
    private float numb;

    public TenYearsTestNumb() {
    }

    public TenYearsTestNumb(String year, float numb) {
        this.year = year;
        this.numb = numb;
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
     * @return numb
     */
    public float getNumb() {
        return numb;
    }

    /**
     * 设置
     * @param numb
     */
    public void setNumb(float numb) {
        this.numb = numb;
    }

    public String toString() {
        return "TenYearsTestNumb{year = " + year + ", numb = " + numb + "}";
    }
}
