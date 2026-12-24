package com.lyh.collegenavigation.ai;
/** Only safe, fixed messages cross the WebSocket boundary. */
public class AiFailure extends RuntimeException {
 private final String code;
 public AiFailure(String code,String message){super(message);this.code=code;}
 public String getCode(){return code;}
}
