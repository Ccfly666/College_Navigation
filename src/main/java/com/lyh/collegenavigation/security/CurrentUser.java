package com.lyh.collegenavigation.security;
import javax.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
@Component
public class CurrentUser {
 public String require(HttpSession ignored){Authentication auth=SecurityContextHolder.getContext().getAuthentication();if(auth==null||!auth.isAuthenticated()||"anonymousUser".equals(auth.getPrincipal()))throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"请先登录");return auth.getName();}
 public String admin(HttpSession session){String owner=require(session);if(SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().noneMatch(a->"ROLE_ADMIN".equals(a.getAuthority())))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"需要管理员身份");return owner;}
}
