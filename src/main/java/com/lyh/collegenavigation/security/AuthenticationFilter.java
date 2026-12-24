package com.lyh.collegenavigation.security;

import com.lyh.collegenavigation.entity.User;
import com.lyh.collegenavigation.mapper.UserMapper;
import org.springframework.stereotype.Component;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import javax.servlet.*;
import javax.servlet.http.*;
import java.io.IOException;
import java.util.Collections;

@Component
public class AuthenticationFilter extends OncePerRequestFilter {
    private final JwtTokens tokens;private final UserMapper users;
    public AuthenticationFilter(JwtTokens tokens,UserMapper users){this.tokens=tokens;this.users=users;}
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)throws ServletException,IOException {
        String username=null;String header=request.getHeader("Authorization");
        if(header!=null) {
            try {if(!header.startsWith("Bearer "))throw new IllegalArgumentException();username=tokens.subject(header.substring(7));}
            catch(IllegalArgumentException e){failure(response,401,"登录凭证无效或已过期");return;}
        } else {
            // Compatibility only: existing chat endpoints read these login-created session attributes.
            HttpSession session=request.getSession(false);Object value=session==null?null:session.getAttribute("user");
            if(value instanceof String)username=(String)value;
        }
        if(username!=null) {
            User user=users.getchatuserdata(username);
            if(user==null){failure(response,401,"账号不存在，请重新登录");return;}
            if(user.getStatus()!=null&&!"正常".equals(user.getStatus())){failure(response,403,"账号已停用");return;}
            String role="管理员".equals(user.getIdentify())?"ROLE_ADMIN":"ROLE_USER";
            SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(username,null,Collections.singletonList(new SimpleGrantedAuthority(role))));
        }
        chain.doFilter(request,response);
    }
    public static void failure(HttpServletResponse response,int status,String message)throws IOException {
        response.setStatus(status);response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":0,\"msg\":\""+message+"\",\"message\":\""+message+"\",\"data\":null}");
    }
}
