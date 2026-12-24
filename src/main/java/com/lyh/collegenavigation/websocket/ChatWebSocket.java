package com.lyh.collegenavigation.websocket;

import com.lyh.collegenavigation.entity.User;
import com.fasterxml.jackson.databind.*;
import com.lyh.collegenavigation.config.*;
import com.lyh.collegenavigation.websocket.*;
import com.lyh.collegenavigation.websocket.*;
import org.springframework.stereotype.Component;
import org.springframework.web.context.support.WebApplicationContextUtils;
import javax.servlet.http.HttpSession;
import javax.websocket.*;
import javax.websocket.server.ServerEndpoint;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Component
@ServerEndpoint(value="/chat",configurator=GetHttpSessionConfig.class)
public class ChatWebSocket {
    // Fan out to all valid connections of the recipient; closing one removes only itself.
    private static final ConcurrentHashMap<String,ConcurrentHashMap<String,ChatWebSocket>> ROUTES=new ConcurrentHashMap<>();
    private static final ObjectMapper JSON=new ObjectMapper();
    private final Object sendLock=new Object();
    private HttpSession login;private Session socket;private String username;private ChatUser profile;private LoginSocketRegistry registry;
    @OnOpen public void open(Session socket,EndpointConfig config)throws IOException {
        this.socket=socket;socket.setMaxTextMessageBufferSize(32768);
        Object value=config.getUserProperties().get(HttpSession.class.getName());
        if(!(value instanceof HttpSession)){reject();return;}
        login=(HttpSession)value;
        try {
            Object name=login.getAttribute("user"),user=login.getAttribute("userinfo");
            if(!(name instanceof String)||!(user instanceof User)||!name.equals(((User)user).getUsername())){reject();return;}
            username=(String)name;profile=new ChatUser((User)user);
            registry=WebApplicationContextUtils.getRequiredWebApplicationContext(login.getServletContext()).getBean(LoginSocketRegistry.class);
            if(!registry.register(login,username,socket,this::unroute)){reject();return;}
            ROUTES.compute(username,(key,group)->{if(group==null)group=new ConcurrentHashMap<>();group.put(socket.getId(),this);return group;});
            if(!valid()){reject();return;}
            broadcast();
        }catch(IllegalStateException e){reject();}
    }
    @OnMessage public void message(String text)throws IOException {
        if(!valid()){reject();return;}
        JsonNode input;
        try { input=JSON.readTree(text); }catch(IOException e){return;}
        if(input==null||!input.path("toname").isTextual()||!input.path("content").isTextual())return;
        String target=input.path("toname").asText(),content=input.path("content").asText();
        if(target.isEmpty()||content.trim().isEmpty()||content.codePointCount(0,content.length())>2000)return;
        ChatMessage message=new ChatMessage(username,content,target);
        Map<String,ChatWebSocket> recipients=ROUTES.get(target);
        if(recipients!=null)for(ChatWebSocket recipient:recipients.values())if(valid()&&recipient.valid())recipient.send(message);
    }
    private boolean valid(){return socket!=null&&socket.isOpen()&&LoginSocketRegistry.authenticated(login,username);}
    private void send(Object message) {
        synchronized(sendLock){if(!valid())return;try{socket.getBasicRemote().sendText(JSON.writeValueAsString(message));}catch(IOException|RuntimeException e){unroute();}}
    }
    private static void broadcast() {
        List<ChatUser> online=new ArrayList<>();
        ROUTES.values().forEach(group->group.values().stream().filter(ChatWebSocket::valid).findFirst().ifPresent(chat->online.add(chat.profile)));
        online.sort(Comparator.comparing(ChatUser::getUsername));
        OnlineUserMessage message=new OnlineUserMessage("system",online);
        ROUTES.values().forEach(group->group.values().forEach(chat->chat.send(message)));
    }
    private void unroute() {
        if(username!=null&&socket!=null)ROUTES.computeIfPresent(username,(key,group)->{group.remove(socket.getId(),this);return group.isEmpty()?null:group;});
        if(registry!=null&&socket!=null)registry.remove(socket);
    }
    private void reject()throws IOException {unroute();if(socket!=null&&socket.isOpen())socket.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY,"请重新登录"));}
    @OnClose public void close(){unroute();broadcast();}
    @OnError public void error(Throwable failure){unroute();try{reject();}catch(IOException ignored){}}
}
