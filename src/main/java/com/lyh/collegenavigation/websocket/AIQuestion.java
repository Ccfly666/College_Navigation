package com.lyh.collegenavigation.websocket;
/** Legacy request DTO; authenticated identity is never taken from username. */
public class AIQuestion {
 public String username;public String content;
 public String getUsername(){return username;}public void setUsername(String value){username=value;}
 public String getContent(){return content;}public void setContent(String value){content=value;}
}
