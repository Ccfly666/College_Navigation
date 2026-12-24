package com.lyh.collegenavigation.dto;

public class SelectCondition extends PageRequest {
    private Integer dataYear;
    public Integer getDataYear(){return dataYear;}
    public void setDataYear(Integer value){dataYear=value;}
    private String examMode="3+1+2";
    private String firstSubject;
    private java.util.List<String> secondarySubjects;
    public String getExamMode(){return examMode;} public void setExamMode(String value){examMode=value;}
    public String getFirstSubject(){return firstSubject;} public void setFirstSubject(String value){firstSubject=value;}
    public java.util.List<String> getSecondarySubjects(){return secondarySubjects;} public void setSecondarySubjects(java.util.List<String> value){secondarySubjects=value;}
    private String sort = "default";
    public String getSort() { return sort; }
    public void setSort(String sort) { this.sort = sort; }

    //    var result = ["贵州","物理","化学","生物","全部","全部",0,1];
    private String  score_province;
    private String  major;
    private String  school_province ;
    private String school_level;
    private int score;


    public SelectCondition() {
    }

    public SelectCondition(String score_province, String major, String school_province, String school_level, int score) {
        this.score_province = score_province;
        this.major = major;
        this.school_province = school_province;
        this.school_level = school_level;
        this.score = score;
    }

    /**
     * 获取
     * @return score_province
     */
    public String getScore_province() {
        return score_province;
    }

    /**
     * 设置
     * @param score_province
     */
    public void setScore_province(String score_province) {
        this.score_province = score_province;
    }

    /**
     * 获取
     * @return major
     */
    public String getMajor() {
        return major;
    }

    /**
     * 设置
     * @param major
     */
    public void setMajor(String major) {
        this.major = major;
    }

    /**
     * 获取
     * @return school_province
     */
    public String getSchool_province() {
        return school_province;
    }

    /**
     * 设置
     * @param school_province
     */
    public void setSchool_province(String school_province) {
        this.school_province = school_province;
    }

    /**
     * 获取
     * @return school_level
     */
    public String getSchool_level() {
        return school_level;
    }

    /**
     * 设置
     * @param school_level
     */
    public void setSchool_level(String school_level) {
        this.school_level = school_level;
    }

    /**
     * 获取
     * @return score
     */
    public int getScore() {
        return score;
    }

    /**
     * 设置
     * @param score
     */
    public void setScore(int score) {
        this.score = score;
    }

    public String toString() {
        return "SelectCondition{score_province = " + score_province + ", major = " + major + ", school_province = " + school_province + ", school_level = " + school_level + ", score = " + score + "}";
    }
}
