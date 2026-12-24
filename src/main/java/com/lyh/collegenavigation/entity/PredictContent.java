package com.lyh.collegenavigation.entity;


import java.util.ArrayList;

public class PredictContent {
    private String type;
    private String typeinfo;
    private int tag;
    ArrayList<String> studythink = new ArrayList<>();

    ArrayList<Integer> typerate=new ArrayList<>();


    public PredictContent() {
    }

    public PredictContent(String type, String typeinfo, int tag, ArrayList<String> studythink, ArrayList<Integer> typerate) {
        this.type = type;
        this.typeinfo = typeinfo;
        this.tag = tag;
        this.studythink = studythink;
        this.typerate = typerate;
    }

    /**
     * 获取
     * @return type
     */
    public String getType() {
        return type;
    }

    /**
     * 设置
     * @param type
     */
    public void setType(String type) {
        this.type = type;
    }

    /**
     * 获取
     * @return typeinfo
     */
    public String getTypeinfo() {
        return typeinfo;
    }

    /**
     * 设置
     * @param typeinfo
     */
    public void setTypeinfo(String typeinfo) {
        this.typeinfo = typeinfo;
    }

    /**
     * 获取
     * @return tag
     */
    public int getTag() {
        return tag;
    }

    /**
     * 设置
     * @param tag
     */
    public void setTag(int tag) {
        this.tag = tag;
    }

    /**
     * 获取
     * @return studythink
     */
    public ArrayList<String> getStudythink() {
        return studythink;
    }

    /**
     * 设置
     * @param studythink
     */
    public void setStudythink(ArrayList<String> studythink) {
        this.studythink = studythink;
    }

    /**
     * 获取
     * @return typerate
     */
    public ArrayList<Integer> getTyperate() {
        return typerate;
    }

    /**
     * 设置
     * @param typerate
     */
    public void setTyperate(ArrayList<Integer> typerate) {
        this.typerate = typerate;
    }

    public String toString() {
        return "PredictContent{type = " + type + ", typeinfo = " + typeinfo + ", tag = " + tag + ", studythink = " + studythink + ", typerate = " + typerate + "}";
    }
}
