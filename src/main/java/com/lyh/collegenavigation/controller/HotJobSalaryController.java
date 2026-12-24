package com.lyh.collegenavigation.controller;

import com.alibaba.fastjson.JSONArray;
import com.lyh.collegenavigation.cache.QueryCache;
import com.lyh.collegenavigation.dto.SubjectQuery;
import com.lyh.collegenavigation.service.MajorStatisticsService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Arrays;

@RestController
public class HotJobSalaryController {
    private final MajorStatisticsService statistics;
    private final QueryCache cache;

    public HotJobSalaryController(MajorStatisticsService statistics, QueryCache cache) {
        this.statistics = statistics;
        this.cache = cache;
    }

    @PostMapping("/gethot_job_salary")
    public JSONArray gethot_job_salary(@RequestBody SubjectQuery query) {
        return cache.get("statistics", Arrays.asList("salary", query.getName()),
                new com.fasterxml.jackson.core.type.TypeReference<JSONArray>() {},
                Duration.ofHours(12), () -> statistics.salaries(query.getName()));
    }
}
