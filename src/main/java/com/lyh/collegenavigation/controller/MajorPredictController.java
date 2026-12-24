package com.lyh.collegenavigation.controller;

import com.lyh.collegenavigation.dto.UserChoice;
import com.lyh.collegenavigation.entity.PredictContent;
import com.lyh.collegenavigation.service.AssessmentService;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MajorPredictController {
    private final AssessmentService assessment;

    public MajorPredictController(AssessmentService assessment) {
        this.assessment = assessment;
    }

    @RequestMapping("/sumbit_questiones")
    public PredictContent getAnswer(@RequestBody UserChoice userChoice) {
        return assessment.evaluate(userChoice);
    }
}
