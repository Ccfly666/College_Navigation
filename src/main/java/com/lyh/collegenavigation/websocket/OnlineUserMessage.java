package com.lyh.collegenavigation.websocket;


import com.lyh.collegenavigation.entity.User;

import java.util.List;

public class OnlineUserMessage {
    public String fromname;  //发送消息的是谁 如果为system说明发送消息的是系统 如果为其他则发送消息的是用户名

    public List<ChatUser> content;


    public OnlineUserMessage() {
    }

    public OnlineUserMessage(String fromname, List<ChatUser> content) {
        this.fromname = fromname;
        this.content = content;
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
    public List<ChatUser> getContent() {
        return content;
    }

    /**
     * 设置
     * @param content
     */
    public void setContent(List<ChatUser> content) {
        this.content = content;
    }

    public String toString() {
        return "OnlineUserMessage{fromname = " + fromname + ", content = " + content + "}";
    }
}
