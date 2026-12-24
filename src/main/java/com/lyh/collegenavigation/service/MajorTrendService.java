package com.lyh.collegenavigation.service;

import com.alibaba.fastjson.JSONArray;
import com.lyh.collegenavigation.cache.QueryCache;
import com.lyh.collegenavigation.common.PageResult;
import com.lyh.collegenavigation.dto.SubjectQuery;
import com.lyh.collegenavigation.entity.User;
import com.lyh.collegenavigation.entity.UserComment;
import com.lyh.collegenavigation.mapper.GetCommentMapper;
import com.lyh.collegenavigation.mapper.UserCommentMapper;
import com.lyh.collegenavigation.mapper.UserMapper;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;

@Service
public class MajorTrendService {
    private final UserMapper users;
    private final UserCommentMapper comments;
    private final GetCommentMapper queries;
    private final MajorStatisticsService statistics;
    private final SentimentService sentiment;
    private final PaginationService pagination;
    private final CommentReactionService reactions;
    private final QueryCache cache;

    public MajorTrendService(UserMapper users, UserCommentMapper comments, GetCommentMapper queries,
                             MajorStatisticsService statistics, SentimentService sentiment,
                             PaginationService pagination, CommentReactionService reactions, QueryCache cache) {
        this.users = users;
        this.comments = comments;
        this.queries = queries;
        this.statistics = statistics;
        this.sentiment = sentiment;
        this.pagination = pagination;
        this.reactions = reactions;
        this.cache = cache;
    }

    public JSONArray abilities(SubjectQuery query) {
        return cache.get("statistics", Arrays.asList("ability", query.getName()),
                new com.fasterxml.jackson.core.type.TypeReference<JSONArray>() {},
                Duration.ofHours(12), () -> statistics.abilities(query.getName()));
    }

    public PageResult<UserComment> comments(SubjectQuery query, String owner) {
        PageResult<UserComment> page = pagination.query(query, () -> queries.getCommentsByMajor(query.getName()));
        reactions.enrich(page.getRecords(), owner);
        return page;
    }

    public int goodCommentCount(SubjectQuery query) {
        return queries.getGoodCommentNumByMajor(query.getName());
    }

    public int badCommentCount(SubjectQuery query) {
        return queries.getBadCommentNumByMajor(query.getName());
    }

    public int neutralCommentCount(SubjectQuery query) {
        return queries.getNatureCommentNumByMajor(query.getName());
    }

    public boolean emotionReady() {
        return sentiment.isReady();
    }

    public int submit(String username, UserComment comment) {
        User author = users.getchatuserdata(username);
        comment.setUsername(author.getUsername());
        comment.setIdentify(author.getIdentify());
        comment.setSrc(author.getSrc());
        if (comment.getMajor() == null || comment.getMajor().trim().isEmpty()
                || comment.getMajor().codePointCount(0, comment.getMajor().length()) > 20) {
            throw new IllegalArgumentException("专业名称长度应为1至20个字符");
        }
        int emotion = sentiment.predict(comment.getComment());
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        comments.insertUserComment(comment.getUsername(), comment.getIdentify(), comment.getComment(),
                emotion, 0, 0, time, comment.getSrc(), comment.getMajor());
        return 1;
    }
}
