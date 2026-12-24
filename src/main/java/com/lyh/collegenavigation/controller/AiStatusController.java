package com.lyh.collegenavigation.controller;
import com.lyh.collegenavigation.ai.AiChatService;
import com.lyh.collegenavigation.common.Result;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController
public class AiStatusController {
 private final AiChatService ai;
 public AiStatusController(AiChatService ai){this.ai=ai;}
 @GetMapping("/api/ai/status") public Result status(){Map<String,Object> status=new LinkedHashMap<>();status.put("configured",ai.configured());status.put("model",ai.model());status.put("maxQuestionCharacters",AiChatService.MAX_QUESTION_CHARACTERS);return Result.success(status);}
}
