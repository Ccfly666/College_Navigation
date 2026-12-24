package com.lyh.collegenavigation.controller;
import com.lyh.collegenavigation.common.Result;
import com.lyh.collegenavigation.security.CurrentUser;
import com.lyh.collegenavigation.service.CommentReactionService;
import javax.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;
@RestController
public class CommentReactionController {
    private final CurrentUser users;private final CommentReactionService reactions;
    public CommentReactionController(CurrentUser users,CommentReactionService reactions){this.users=users;this.reactions=reactions;}
    public static class Input {public Integer state;}
    @PutMapping("/api/comments/{id}/reaction") public Result set(@PathVariable int id,@RequestBody Input input,HttpSession session){return Result.success(reactions.set(users.require(session),id,input.state));}
}
