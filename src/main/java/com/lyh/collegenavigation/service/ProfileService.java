package com.lyh.collegenavigation.service;

import com.lyh.collegenavigation.entity.User;
import com.lyh.collegenavigation.mapper.UserMapper;
import org.springframework.stereotype.Service;
import java.util.*;

@Service
public class ProfileService {
    private static final Set<String> EDITABLE=new HashSet<>(Arrays.asList("sex","phone","email","src"));
    private final UserMapper users;
    public ProfileService(UserMapper users){this.users=users;}
    public User update(String username,Map<String,Object> input) {
        if(input==null||input.isEmpty()||!EDITABLE.containsAll(input.keySet()))throw new IllegalArgumentException("只允许修改性别、电话、邮箱和头像");
        User user=users.getchatuserdata(username);
        if(user==null)throw new IllegalArgumentException("账号不存在");
        String sex=value(input,"sex",user.getSex(),10),phone=value(input,"phone",user.getPhone(),20),email=value(input,"email",user.getEmail(),20),src=value(input,"src",user.getSrc(),50);
        if(!Arrays.asList("男","女","未知").contains(sex))throw new IllegalArgumentException("性别选项无效");
        if(!phone.isEmpty()&&!phone.matches("[+0-9()\\- ]{3,20}"))throw new IllegalArgumentException("电话号码格式无效");
        if(!email.isEmpty()&&!email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))throw new IllegalArgumentException("邮箱格式无效");
        if(!src.matches("icon \\(([1-9]|[1-6][0-9]|7[0-5]|Lee|Zhang|Yang)\\)"))throw new IllegalArgumentException("头像选项无效");
        users.updateProfile(username,sex,phone,email,src);
        return users.getchatuserdata(username);
    }
    private static String value(Map<String,Object> input,String key,String old,int max) {
        Object value=input.containsKey(key)?input.get(key):old;
        if(value!=null&&!(value instanceof String))throw new IllegalArgumentException("资料字段应为文本");
        String text=value==null?"":((String)value).trim();
        if(text.codePointCount(0,text.length())>max)throw new IllegalArgumentException("资料字段超过长度限制: "+key);
        return text;
    }
}
