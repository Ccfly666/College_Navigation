package com.lyh.collegenavigation.service;

import com.lyh.collegenavigation.common.ProfileValidator;
import com.lyh.collegenavigation.common.Result;
import com.lyh.collegenavigation.entity.User;
import com.lyh.collegenavigation.mapper.SignMapper;
import com.lyh.collegenavigation.mapper.UserMapper;
import com.lyh.collegenavigation.security.Passwords;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

@Service
public class UserAccountService {
    private static final List<String> IDENTITIES =
            Arrays.asList("高考生", "本科生", "教师", "家长", "研究生", "博士", "学生", "其他");

    private final UserMapper users;
    private final SignMapper signs;
    private final Passwords passwords;

    public UserAccountService(UserMapper users, SignMapper signs, Passwords passwords) {
        this.users = users;
        this.signs = signs;
        this.passwords = passwords;
    }

    public User authenticate(String username, String password) {
        User account = username == null ? null : users.credentials(username);
        if (account == null || !passwords.matches(password, account.getPassword())) {
            return null;
        }
        if (account.getStatus() != null && !"正常".equals(account.getStatus())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "账号已停用");
        }
        return account;
    }

    public User chatUser(String username) {
        return users.getchatuserdata(username);
    }

    public Result register(User user) {
        ProfileValidator.validate(user);
        String identity = user.getIdentify() == null ? "高考生" : user.getIdentify().trim();
        if (!IDENTITIES.contains(identity)) {
            throw new IllegalArgumentException("注册身份无效");
        }
        String hash = passwords.encode(user.getPassword());
        if (users.find_user(user.getUsername()) != 0) {
            return Result.error("用户名已存在");
        }
        return signs.sign_user(user.getUsername(), hash, identity, user.getSex(), user.getPhone(),
                user.getEmail(), LocalDate.now().toString()) == 1 ? Result.success() : Result.error();
    }
}
