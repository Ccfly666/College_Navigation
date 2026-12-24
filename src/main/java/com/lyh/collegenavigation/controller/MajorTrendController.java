package com.lyh.collegenavigation.controller;

import com.alibaba.fastjson.JSONArray;
import com.lyh.collegenavigation.common.Result;
import com.lyh.collegenavigation.dto.SubjectQuery;
import com.lyh.collegenavigation.entity.UserComment;
import com.lyh.collegenavigation.security.CurrentUser;
import com.lyh.collegenavigation.service.MajorTrendService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;

@RestController
public class MajorTrendController {
    private final MajorTrendService service;
    private final CurrentUser current;

    public MajorTrendController(MajorTrendService service, CurrentUser current) {
        this.service = service;
        this.current = current;
    }

    @PostMapping("/getmajor_ability")
    public JSONArray abilities(@RequestBody SubjectQuery query) {
        return service.abilities(query);
    }

    @PostMapping("/get_comment")
    public Result get_comment(@RequestBody SubjectQuery query) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String owner = auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())
                ? "" : auth.getName();
        return Result.success(service.comments(query, owner));
    }

    @PostMapping("/get_goodcomment")
    public Result good(@RequestBody SubjectQuery query) {
        return Result.success(service.goodCommentCount(query));
    }

    @PostMapping("/get_badcomment")
    public Result bad(@RequestBody SubjectQuery query) {
        return Result.success(service.badCommentCount(query));
    }

    @PostMapping("/get_naturecomment")
    public Result neutral(@RequestBody SubjectQuery query) {
        return Result.success(service.neutralCommentCount(query));
    }

    @PostMapping("/init_emotionmodel")
    public int initialize() {
        return service.emotionReady() ? 1 : 0;
    }

    @PostMapping("/submit_comment")
    public int submit(@RequestBody UserComment comment, HttpSession session) {
        return service.submit(current.require(session), comment);
    }
}
