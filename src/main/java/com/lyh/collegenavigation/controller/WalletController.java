package com.lyh.collegenavigation.controller;
import com.lyh.collegenavigation.security.CurrentUser;
import com.lyh.collegenavigation.service.RechargeService;
import com.lyh.collegenavigation.service.WalletService;
import com.lyh.collegenavigation.common.Result;
import org.springframework.web.bind.annotation.*;
import javax.servlet.http.HttpSession;
import java.math.BigDecimal;
@RestController
public class WalletController {
    private final WalletService wallet; private final CurrentUser users;private final RechargeService requests;
    public WalletController(WalletService wallet,CurrentUser users,RechargeService requests){this.wallet=wallet;this.users=users;this.requests=requests;}
    public static class Recharge {public BigDecimal amount;public String requestKey;public String channel;}
    @GetMapping("/api/wallet") public Result get(@RequestParam(defaultValue="1")int pageNum,HttpSession session){return Result.success(wallet.summary(users.require(session),pageNum));}
    @PostMapping("/api/wallet/recharge") public Result recharge(@RequestBody Recharge input,HttpSession session){return Result.success(requests.submit(users.require(session),input.amount,input.channel,input.requestKey));}
    @GetMapping("/api/wallet/requests") public Result requests(HttpSession session){return Result.success(requests.list(users.require(session)));}
    @GetMapping("/api/admin/recharges") public Result queue(HttpSession session){users.admin(session);return Result.success(requests.queue());}
    @PostMapping("/api/admin/recharges/{id}/review") public Result review(@PathVariable long id,@RequestParam boolean approve,HttpSession session){users.admin(session);return Result.success(requests.review(users.require(session),id,approve));}
}
