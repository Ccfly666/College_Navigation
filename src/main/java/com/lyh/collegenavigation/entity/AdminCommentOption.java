package com.lyh.collegenavigation.entity;
import com.lyh.collegenavigation.dto.PageRequest;

public class AdminCommentOption extends PageRequest {
    private String emotion;
    private String range;
    private String findcomment;
    private  String sort;

    public AdminCommentOption() {
    }

    public AdminCommentOption(String emotion, String range, String findcomment, String sort) {
        this.emotion = emotion;
        this.range = range;
        this.findcomment = findcomment;
        this.sort = sort;
    }

    /**
     * 获取
     * @return emotion
     */
    public String getEmotion() {
        return emotion;
    }

    /**
     * 设置
     * @param emotion
     */
    public void setEmotion(String emotion) {
        this.emotion = emotion;
    }

    /**
     * 获取
     * @return range
     */
    public String getRange() {
        return range;
    }

    /**
     * 设置
     * @param range
     */
    public void setRange(String range) {
        this.range = range;
    }

    /**
     * 获取
     * @return findcomment
     */
    public String getFindcomment() {
        return findcomment;
    }

    /**
     * 设置
     * @param findcomment
     */
    public void setFindcomment(String findcomment) {
        this.findcomment = findcomment;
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
        return "AdminCommentOption{emotion = " + emotion + ", range = " + range + ", findcomment = " + findcomment + ", sort = " + sort + "}";
    }
}
