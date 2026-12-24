package com.lyh.collegenavigation.service;

import com.lyh.collegenavigation.entity.QuestionData;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Service
public class QuestionnaireService {
    public QuestionData load() throws IOException {
        List<String> content = lines("question_content.txt");
        List<String> answers = lines("question_answer.txt");
        if (content.size() != 124 || answers.size() != 124) {
            throw new IOException("题库数量应为124");
        }
        QuestionData data = new QuestionData();
        data.getContent().addAll(content);
        for (String answer : answers) {
            data.getAnswer().add(answer.split(","));
        }
        data.setSum(content.size());
        return data;
    }

    private List<String> lines(String file) throws IOException {
        List<String> lines = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new ClassPathResource("static/data/question_data/" + file).getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line);
            }
        }
        return lines;
    }
}
