package com.lyh.collegenavigation.websocket;

public class ChatMessage {
    public String fromname;

    public  String content;
    public  String toname;


    public ChatMessage() {
    }

    public ChatMessage(String fromname, String content, String toname) {
        this.fromname = fromname;
        this.content = content;
        this.toname = toname;
    }

    /**
     * 获取
     * @return fromname
     */
    public String getFromname() {
        return fromname;
    }

    /**
     * 设置
     * @param fromname
     */
    public void setFromname(String fromname) {
        this.fromname = fromname;
    }

    /**
     * 获取
     * @return content
     */
    public String getContent() {
        return content;
    }

    /**
     * 设置
     * @param content
     */
    public void setContent(String content) {
        this.content = content;
    }

    /**
     * 获取
     * @return toname
     */
    public String getToname() {
        return toname;
    }

    /**
     * 设置
     * @param toname
     */
    public void setToname(String toname) {
        this.toname = toname;
    }

    public String toString() {
        return "Usermessage{fromname = " + fromname + ", content = " + content + ", toname = " + toname + "}";
    }
}
