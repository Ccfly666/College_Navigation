package com.lyh.collegenavigation.controller;

import com.lyh.collegenavigation.common.PageResult;
import com.lyh.collegenavigation.entity.AdminCommentOption;
import com.lyh.collegenavigation.entity.AdminGoodsOption;
import com.lyh.collegenavigation.entity.AdminUserOption;
import com.lyh.collegenavigation.entity.Goods;
import com.lyh.collegenavigation.entity.User;
import com.lyh.collegenavigation.entity.UserComment;
import com.lyh.collegenavigation.service.AdminService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
public class AdminController {
    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @PostMapping("/admin_getusers")
    public PageResult<User> getUsers(@RequestBody AdminUserOption requestParams) {
        return adminService.getUsers(requestParams);
    }

    @PostMapping("/admin_getcomments")
    public PageResult<UserComment> getComments(@RequestBody AdminCommentOption requestParams) {
        return adminService.getComments(requestParams);
    }

    @PostMapping("/admin_getgoods")
    public PageResult<Goods> getgoods(@RequestBody AdminGoodsOption requestParams) {
        return adminService.getGoods(requestParams);
    }

    @PostMapping("/admin_deleteuser")
    public int deleteuser(@RequestBody Map<String, String> param) {
        return adminService.deleteUser(param);
    }

    @PostMapping("/admin_deletecomment")
    public int deletecomment(@RequestBody Map<String, Long> param) {
        return adminService.deleteComment(param);
    }

    @PostMapping("/admin_deletegoods")
    public int deletegoods(@RequestBody Map<String, String> input) {
        return adminService.deleteGoods(input);
    }

    @PostMapping("/admin_manydeleteuser")
    public int manyDeleteUsers(@RequestBody Map<String, List<String>> params) {
        return adminService.manyDeleteUsers(params);
    }

    @PostMapping("/admin_manydeletecomment")
    public int manyDeleteComments(@RequestBody Map<String, List<Long>> params) {
        return adminService.manyDeleteComments(params);
    }

    @PostMapping("/admin_manydeletegoods")
    public int manyDeleteGoods(@RequestBody Map<String, List<String>> input) {
        return adminService.manyDeleteGoods(input);
    }

    @PostMapping("/admin_adduser")
    public int addUser(@RequestBody Map<String, Object> addUserData) {
        return adminService.addUser(addUserData);
    }

    @PostMapping("/admin_addgoods")
    public int addGoods(@RequestBody Map<String, Object> input) {
        return adminService.addGoods(input);
    }

    @PostMapping("/admin_edituser")
    public int editUser(@RequestBody Map<String, Object> editUserData) {
        return adminService.editUser(editUserData);
    }

    @PostMapping("/admin_editcomment")
    public int editComment(@RequestBody Map<String, Object> editCommentData) {
        return adminService.editComment(editCommentData);
    }

    @PostMapping("/admin_editgoods")
    public int editGoods(@RequestBody Map<String, Object> input) {
        return adminService.editGoods(input);
    }
}
