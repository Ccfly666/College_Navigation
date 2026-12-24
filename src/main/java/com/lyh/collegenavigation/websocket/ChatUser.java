package com.lyh.collegenavigation.websocket;
import com.lyh.collegenavigation.entity.User;
/** Public online-list fields only. Never serialize the private account entity. */
public final class ChatUser {
    private final String username,src,identify;
    public ChatUser(User user) { username=user.getUsername();src=user.getSrc();identify=user.getIdentify(); }
    public String getUsername(){return username;}
    public String getSrc(){return src;}
    public String getIdentify(){return identify;}
}
