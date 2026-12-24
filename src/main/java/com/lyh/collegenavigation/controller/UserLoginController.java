package com.lyh.collegenavigation.controller;

import com.lyh.collegenavigation.common.Result;
import com.lyh.collegenavigation.entity.User;
import com.lyh.collegenavigation.security.CurrentUser;
import com.lyh.collegenavigation.security.JwtTokens;
import com.lyh.collegenavigation.service.UserAccountService;
import com.lyh.collegenavigation.websocket.LoginSocketRegistry;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
public class UserLoginController {
    private final UserAccountService accounts;
    private final LoginSocketRegistry sockets;
    private final com.lyh.collegenavigation.service.ProfileService profiles;
    private final CurrentUser current;
    private final JwtTokens tokens;

    public UserLoginController(UserAccountService accounts, LoginSocketRegistry sockets,
                               com.lyh.collegenavigation.service.ProfileService profiles,
                               CurrentUser current, JwtTokens tokens) {
        this.accounts = accounts;
        this.sockets = sockets;
        this.profiles = profiles;
        this.current = current;
        this.tokens = tokens;
    }

    @PostMapping("/identify")
    public Result identify(@RequestBody User input, HttpSession session, HttpServletRequest request) {
        User account = accounts.authenticate(input.getUsername(), input.getPassword());
        if (account == null) {
            return Result.error("用户名或密码错误");
        }
        session.removeAttribute("user");
        sockets.revoke(session);
        request.changeSessionId();
        session.setAttribute("user", account.getUsername());
        session.setAttribute("userinfo", accounts.chatUser(account.getUsername()));
        Map<String, Object> login = new LinkedHashMap<>();
        login.put("token", tokens.issue(account.getUsername()));
        login.put("tokenType", "Bearer");
        login.put("expiresIn", tokens.expiresIn());
        login.put("username", account.getUsername());
        login.put("identify", account.getIdentify());
        return Result.success(login);
    }

    @RequestMapping("/getusername")
    public User getusername(HttpSession session) {
        return accounts.chatUser(current.require(session));
    }

    @PostMapping("/logout")
    public Result logout(HttpSession session) {
        session.removeAttribute("user");
        sockets.revoke(session);
        session.invalidate();
        return Result.success();
    }

    @PutMapping("/api/profile")
    public Result profile(@RequestBody Map<String,Object> input, HttpSession session) {
        String username = current.require(session);
        User user = profiles.update(username, input);
        if (username.equals(session.getAttribute("user"))) {
            session.setAttribute("userinfo", user);
        }
        return Result.success(user);
    }

    @PostMapping("/signin")
    public Result signin(@RequestBody User user) {
        return accounts.register(user);
    }
}
