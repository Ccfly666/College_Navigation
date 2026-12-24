package com.lyh.collegenavigation.entity;

public class UserComment {
    private int reaction;
    public int getReaction(){return reaction;}
    public void setReaction(int reaction){this.reaction=reaction;}
    private  int id;
    private String username;
    private  String identify;
    private String comment;
    private  int emotion;
    private int good;
    private int bad;
    private  String time;
    private  String src;
    private  String major;

    public UserComment() {
    }

    public UserComment(int id, String username, String identify, String comment, int emotion, int good, int bad, String time, String src, String major) {
        this.id = id;
        this.username = username;
        this.identify = identify;
        this.comment = comment;
        this.emotion = emotion;
        this.good = good;
        this.bad = bad;
        this.time = time;
        this.src = src;
        this.major = major;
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
     * @return username
     */
    public String getUsername() {
        return username;
    }

    /**
     * 设置
     * @param username
     */
    public void setUsername(String username) {
        this.username = username;
    }

    /**
     * 获取
     * @return identify
     */
    public String getIdentify() {
        return identify;
    }

    /**
     * 设置
     * @param identify
     */
    public void setIdentify(String identify) {
        this.identify = identify;
    }

    /**
     * 获取
     * @return comment
     */
    public String getComment() {
        return comment;
    }

    /**
     * 设置
     * @param comment
     */
    public void setComment(String comment) {
        this.comment = comment;
    }

    /**
     * 获取
     * @return emotion
     */
    public int getEmotion() {
        return emotion;
    }

    /**
     * 设置
     * @param emotion
     */
    public void setEmotion(int emotion) {
        this.emotion = emotion;
    }

    /**
     * 获取
     * @return good
     */
    public int getGood() {
        return good;
    }

    /**
     * 设置
     * @param good
     */
    public void setGood(int good) {
        this.good = good;
    }

    /**
     * 获取
     * @return bad
     */
    public int getBad() {
        return bad;
    }

    /**
     * 设置
     * @param bad
     */
    public void setBad(int bad) {
        this.bad = bad;
    }

    /**
     * 获取
     * @return time
     */
    public String getTime() {
        return time;
    }

    /**
     * 设置
     * @param time
     */
    public void setTime(String time) {
        this.time = time;
    }

    /**
     * 获取
     * @return src
     */
    public String getSrc() {
        return src;
    }

    /**
     * 设置
     * @param src
     */
    public void setSrc(String src) {
        this.src = src;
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

    public String toString() {
        return "UserComment{id = " + id + ", username = " + username + ", identify = " + identify + ", comment = " + comment + ", emotion = " + emotion + ", good = " + good + ", bad = " + bad + ", time = " + time + ", src = " + src + ", major = " + major + "}";
    }
}
