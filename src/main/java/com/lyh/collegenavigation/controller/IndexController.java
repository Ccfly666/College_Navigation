package com.lyh.collegenavigation.controller;

import com.lyh.collegenavigation.common.Result;
import com.lyh.collegenavigation.service.HomeStatisticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

@RestController
public class IndexController {
    private final HomeStatisticsService statistics;

    public IndexController(HomeStatisticsService statistics) {
        this.statistics = statistics;
    }

    @RequestMapping("/china")
    public Result getProvinceTestNumb() {
        return Result.success(statistics.provincePopulation());
    }

    @RequestMapping("/tenYearsTestNumb")
    public Result gettenYearsTestNumb() {
        return Result.success(statistics.tenYearPopulation());
    }

    @RequestMapping("/majorrate")
    public Result getmajorrate() {
        return Result.success(statistics.majorRate());
    }

    @RequestMapping("/majorselectrate")
    public Result getmajorselectrate() {
        return Result.success(statistics.majorSelectRate());
    }

    @RequestMapping("/newtestscore33")
    public Result getnewtestscore33() {
        return Result.success(statistics.newTestScore33());
    }

    @RequestMapping("/oldtestscore")
    public ResponseEntity<String> getLifeExpectancyTable() throws IOException {
        return ResponseEntity.ok(statistics.oldTestScoreJson());
    }

    @RequestMapping("/end_hive_connect")
    public void end_hive_connect() {
        // Compatibility endpoint: current statistics use MySQL; no Hive session is opened.
    }
}
