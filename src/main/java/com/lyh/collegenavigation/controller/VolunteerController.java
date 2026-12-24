package com.lyh.collegenavigation.controller;
import com.lyh.collegenavigation.common.Result;
import com.lyh.collegenavigation.dto.SelectCondition;
import com.lyh.collegenavigation.service.VolunteerService;
import org.springframework.web.bind.annotation.*;
@RestController
public class VolunteerController {
    private final VolunteerService service;
    public VolunteerController(VolunteerService service) { this.service=service; }
    @PostMapping("/start_select")
    public Result select(@RequestBody SelectCondition condition) { return Result.success(service.search(condition)); }
}
