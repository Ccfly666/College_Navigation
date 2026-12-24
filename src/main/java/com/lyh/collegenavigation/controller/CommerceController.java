package com.lyh.collegenavigation.controller;
import com.lyh.collegenavigation.dto.OrderRequest;
import com.lyh.collegenavigation.security.CurrentUser;
import com.lyh.collegenavigation.service.CartService;
import com.lyh.collegenavigation.service.OrderService;
import com.lyh.collegenavigation.common.Result;
import com.lyh.collegenavigation.cache.QueryCache;
import org.springframework.web.bind.annotation.*;
import javax.servlet.http.HttpSession;
import java.util.*;
@RestController
public class CommerceController {
 private final CurrentUser users;private final CartService cart;private final OrderService orders;private final QueryCache cache;
 public CommerceController(CurrentUser users,CartService cart,OrderService orders,QueryCache cache){this.users=users;this.cart=cart;this.orders=orders;this.cache=cache;}
 public static class CartInput{public int productId,quantity;}
 @GetMapping("/api/cart") public Result cart(HttpSession session){return Result.success(cart.list(users.require(session)));}
 @PostMapping("/api/cart/items") public Result add(@RequestBody CartInput input,HttpSession session){cart.add(users.require(session),input.productId,input.quantity);return cart(session);}
 @PutMapping("/api/cart/items/{id}") public Result update(@PathVariable long id,@RequestBody CartInput input,HttpSession session){cart.quantity(users.require(session),id,input.quantity);return cart(session);}
 @DeleteMapping("/api/cart/items/{id}") public Result delete(@PathVariable long id,HttpSession session){cart.remove(users.require(session),id);return cart(session);}
 @PostMapping("/api/orders") public Result create(@RequestBody OrderRequest request,HttpSession session){return Result.success(orders.create(users.require(session),request));}
 @GetMapping("/api/orders") public Result list(@RequestParam(defaultValue="1")int pageNum,@RequestParam(defaultValue="10")int pageSize,HttpSession session){return Result.success(orders.list(users.require(session),pageNum,pageSize));}
 @GetMapping("/api/orders/{number}") public Result detail(@PathVariable String number,HttpSession session){return Result.success(orders.detail(users.require(session),number));}
 @PostMapping("/api/orders/{number}/cancel") public Result cancel(@PathVariable String number,HttpSession session){return Result.success(orders.cancel(users.require(session),number));}
 @PostMapping({"/api/orders/{number}/wallet-pay","/api/orders/{number}/simulate-pay"}) public Result pay(@PathVariable String number,HttpSession session){return Result.success(orders.simulatePay(users.require(session),number));}
 @GetMapping("/api/admin/cache/metrics") public Result metrics(HttpSession session){users.admin(session);return Result.success(cache.metrics());}
}
