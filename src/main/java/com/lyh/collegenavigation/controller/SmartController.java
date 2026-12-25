package com.lyh.collegenavigation.controller;
import com.lyh.collegenavigation.recommendation.SmartService;
import com.lyh.collegenavigation.recommendation.SmartTypes;
import static com.lyh.collegenavigation.recommendation.SmartTypes.*;
import com.lyh.collegenavigation.common.Result;
import com.lyh.collegenavigation.security.CurrentUser;
import com.lyh.collegenavigation.dto.UserChoice;
import com.lyh.collegenavigation.entity.PredictContent;
import com.lyh.collegenavigation.service.AssessmentService;
import javax.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/smart")
public class SmartController {
 private final SmartService service;private final CurrentUser users;private final AssessmentService assessmentService;
 public SmartController(SmartService service,CurrentUser users,AssessmentService assessmentService){this.service=service;this.users=users;this.assessmentService=assessmentService;}
 @PostMapping("/assessment/preview") public PredictContent assessmentPreview(HttpSession s){
  users.admin(s);
  int[] answers=new int[124];
  int[] counts={16,18,8,10,8,12};
  for(int i=0;i<120;i++)answers[i]=i%20<counts[i/20]?1:2;
  answers[120]=1;answers[121]=2;answers[122]=1;answers[123]=2;
  UserChoice choice=new UserChoice();choice.setAnswer_choose(answers);
  return assessmentService.evaluate(choice);
 }
 @GetMapping("/catalog") public Result catalog(){return Result.success(service.catalog());}
 @GetMapping("/profile") public Result profile(HttpSession s){return Result.success(service.profileView(users.require(s)));}
 @PutMapping("/profile") public Result profile(@RequestBody Profile p,HttpSession s){return Result.success(service.saveProfile(users.require(s),p));}
 @PostMapping("/assessment") public Result assessment(@RequestBody Assessment a,HttpSession s){return Result.success(service.saveAssessment(users.require(s),a));}
 @GetMapping("/favorites") public Result favorites(HttpSession s){return Result.success(service.favorites(users.require(s)));}
 @PostMapping("/favorites") public Result favorite(@RequestBody Favorite f,HttpSession s){service.favorite(users.require(s),f,true);return Result.success(null);}
 @DeleteMapping("/favorites") public Result unfavorite(@RequestBody Favorite f,HttpSession s){service.favorite(users.require(s),f,false);return Result.success(null);}
 @GetMapping("/history") public Result history(HttpSession s){return Result.success(service.history(users.require(s)));}
 @PostMapping("/history") public Result history(@RequestBody Event e,HttpSession s){service.record(users.require(s),e);return Result.success(null);}
 @DeleteMapping("/history") public Result history(@RequestParam(required=false)Long id,HttpSession s){service.deleteHistory(users.require(s),id);return Result.success(null);}
 @PostMapping("/preview") public Result preview(@RequestBody Generate g,HttpSession s){return Result.success(service.generate(users.require(s),g));}
 @GetMapping("/plans") public Result plans(HttpSession s){return Result.success(service.plans(users.require(s)));}
 @GetMapping("/plans/{id}") public Result plan(@PathVariable long id,HttpSession s){return Result.success(service.plan(users.require(s),id));}
 @PostMapping("/plans") public Result save(@RequestBody Save p,HttpSession s){return Result.success(service.save(users.require(s),p));}
 @PostMapping("/plans/{id}/copy") public Result copy(@PathVariable long id,@RequestParam(required=false)String name,HttpSession s){return Result.success(service.copy(users.require(s),id,name));}
 public static class Rename {public String name;public long version;}
 @PatchMapping("/plans/{id}") public Result rename(@PathVariable long id,@RequestBody Rename r,HttpSession s){service.rename(users.require(s),id,r.name,r.version);return Result.success(null);}
 @DeleteMapping("/plans/{id}") public Result delete(@PathVariable long id,@RequestParam long version,HttpSession s){service.delete(users.require(s),id,version);return Result.success(null);}
 @GetMapping("/compare") public Result compare(@RequestParam long a,@RequestParam long b,HttpSession s){return Result.success(service.compare(users.require(s),a,b));}
 @GetMapping("/resolve") public Result resolve(@RequestParam long admissionId,HttpSession s){return Result.success(service.resolve(users.require(s),admissionId));}
 @GetMapping("/resolve-relation") public Result relation(@RequestParam long relationId,HttpSession s){return Result.success(service.resolveRelation(users.require(s),relationId));}
 @GetMapping("/favorites/{id}/details") public Result favoriteDetails(@PathVariable long id,HttpSession s){return Result.success(service.favoriteDetails(users.require(s),id));}
}
