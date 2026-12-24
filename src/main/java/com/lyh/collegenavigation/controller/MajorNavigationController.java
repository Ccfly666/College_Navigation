package com.lyh.collegenavigation.controller;

import com.lyh.collegenavigation.entity.QuestionData;
import com.lyh.collegenavigation.service.QuestionnaireService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

@RestController
public class MajorNavigationController {
    private final QuestionnaireService questionnaire;

    public MajorNavigationController(QuestionnaireService questionnaire) {
        this.questionnaire = questionnaire;
    }

    @RequestMapping("/getquestiones")
    public QuestionData getquestiones() throws IOException {
        return questionnaire.load();
    }
}
