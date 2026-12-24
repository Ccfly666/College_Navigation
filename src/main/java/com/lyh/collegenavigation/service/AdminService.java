package com.lyh.collegenavigation.service;

import com.lyh.collegenavigation.common.PageResult;
import com.lyh.collegenavigation.common.ProfileValidator;
import com.lyh.collegenavigation.entity.AdminCommentOption;
import com.lyh.collegenavigation.entity.AdminGoodsOption;
import com.lyh.collegenavigation.entity.AdminUserOption;
import com.lyh.collegenavigation.entity.Goods;
import com.lyh.collegenavigation.entity.User;
import com.lyh.collegenavigation.entity.UserComment;
import com.lyh.collegenavigation.mapper.AdminMapper;
import com.lyh.collegenavigation.security.Passwords;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class AdminService {
    private final AdminMapper adminMapper;
    private final ProductAdminService products;
    private final PaginationService pagination;
    private final Passwords passwords;

    public AdminService(AdminMapper adminMapper, ProductAdminService products,
                        PaginationService pagination, Passwords passwords) {
        this.adminMapper = adminMapper;
        this.products = products;
        this.pagination = pagination;
        this.passwords = passwords;
    }

    public PageResult<User> getUsers(AdminUserOption requestParams) {
        return pagination.query(requestParams, () -> adminMapper.findUsersByConditions(requestParams));
    }

    public PageResult<UserComment> getComments(AdminCommentOption requestParams) {
        return pagination.query(requestParams, () -> adminMapper.findCommentsByConditions(requestParams));
    }

    public PageResult<Goods> getGoods(AdminGoodsOption requestParams) {
        return pagination.query(requestParams, () -> adminMapper.findGoodsByConditions(requestParams));
    }

    public int deleteUser(Map<String, String> param) {
        return adminMapper.deleteByUsername(param.get("username"));
    }

    public int deleteComment(Map<String, Long> param) {
        Long id = param.get("id");
        if (id == null || id < 1) {
            throw new IllegalArgumentException("请选择有效评论ID");
        }
        return adminMapper.deleteCommentById(id);
    }

    public int deleteGoods(Map<String, String> input) {
        int id = input.containsKey("id") ? Integer.parseInt(input.get("id")) : products.resolve(input.get("goodsname"));
        return products.remove(Collections.singletonList(id));
    }

    public int manyDeleteUsers(Map<String, List<String>> params) {
        List<String> usernames = params.get("manydeltarget");
        int successCount = 0;
        for (String username : usernames) {
            if (adminMapper.deleteByUsername(username) >= 1) {
                successCount++;
            }
        }
        return successCount;
    }

    public int manyDeleteComments(Map<String, List<Long>> params) {
        List<Long> ids = params.get("ids");
        if (ids == null || ids.isEmpty() || ids.size() > 100
                || ids.stream().anyMatch(id -> id == null || id < 1)) {
            throw new IllegalArgumentException("请选择1至100个有效评论ID");
        }
        return adminMapper.deleteCommentsByIds(new ArrayList<>(new LinkedHashSet<>(ids)));
    }

    public int manyDeleteGoods(Map<String, List<String>> input) {
        List<Integer> ids = new ArrayList<>();
        for (String id : input.get("manydeltarget")) {
            ids.add(Integer.parseInt(id));
        }
        return products.remove(ids);
    }

    public int addUser(Map<String, Object> addUserData) {
        User user = new User();
        user.setUsername((String) addUserData.get("username"));
        user.setPassword(passwords.encode((String) addUserData.get("password")));
        user.setMoney(java.math.BigDecimal.ZERO);
        user.setIdentify((String) addUserData.get("identify"));
        user.setSex((String) addUserData.get("sex"));
        user.setPhone((String) addUserData.get("phone"));
        user.setEmail((String) addUserData.get("email"));
        user.setSrc((String) addUserData.get("src"));
        user.setStatus((String) addUserData.getOrDefault("status", "正常"));
        ProfileValidator.validate(user);
        return adminMapper.insertUser(user) > 0 ? 1 : 0;
    }

    public int addGoods(Map<String, Object> input) {
        return products.create(input);
    }

    public int editUser(Map<String, Object> editUserData) {
        if (!Objects.equals(editUserData.get("newusername"), editUserData.get("oldusername"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "用户名作为订单关联标识，暂不允许修改");
        }
        return adminMapper.updateUserByUsername(editUserData) > 0 ? 1 : 0;
    }

    public int editComment(Map<String, Object> editCommentData) {
        String emotionStr = (String) editCommentData.get("emotion");
        int emotion;
        switch (emotionStr == null ? "" : emotionStr) {
            case "正向":
                emotion = 1;
                break;
            case "负向":
                emotion = 0;
                break;
            case "中性":
                emotion = 2;
                break;
            default:
                emotion = 0;
                break;
        }
        editCommentData.put("emotion", emotion);
        return adminMapper.updateCommentById(editCommentData) > 0 ? 1 : 0;
    }

    public int editGoods(Map<String, Object> input) {
        return products.update(input);
    }
}
