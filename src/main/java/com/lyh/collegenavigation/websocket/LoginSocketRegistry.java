package com.lyh.collegenavigation.websocket;

import org.springframework.stereotype.Component;
import javax.servlet.http.*;
import javax.websocket.*;
import java.util.*;

/** Connections belong to one login Session, not to every login of a username. */
@Component
public class LoginSocketRegistry implements HttpSessionListener {
    private final Map<String,Map<Session,Runnable>> sockets = new HashMap<>();
    public static boolean authenticated(HttpSession login,String username) {
        try { return login!=null && username!=null && username.equals(login.getAttribute("user")); }
        catch(IllegalStateException e) { return false; }
    }
    public synchronized boolean register(HttpSession login,String username,Session socket,Runnable cancel) {
        if(!authenticated(login,username))return false;
        sockets.computeIfAbsent(login.getId(),id->new HashMap<>()).put(socket,cancel);
        return true;
    }
    public synchronized void remove(Session socket) {
        sockets.values().forEach(group->group.remove(socket));
        sockets.values().removeIf(Map::isEmpty);
    }
    public void revoke(HttpSession login) { revoke(login.getId()); }
    private void revoke(String id) {
        Map<Session,Runnable> group;
        synchronized(this) { group=sockets.remove(id); }
        if(group==null)return;
        group.forEach((socket,cancel)->{
            try { cancel.run(); } catch(RuntimeException ignored) { }
            try { if(socket.isOpen())socket.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY,"登录已失效，请重新登录")); }
            catch(Exception ignored) { }
        });
    }
    @Override public void sessionDestroyed(HttpSessionEvent event) { revoke(event.getSession().getId()); }
}
