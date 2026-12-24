package com.lyh.collegenavigation.controller;
import com.lyh.collegenavigation.config.*;
import com.lyh.collegenavigation.controller.*;
import com.lyh.collegenavigation.dto.*;
import com.lyh.collegenavigation.mapper.*;
import com.lyh.collegenavigation.mq.*;
import com.lyh.collegenavigation.security.*;
import com.lyh.collegenavigation.service.*;
import org.springframework.web.bind.annotation.*;
import javax.servlet.http.HttpSession;
import java.util.*;
@RestController
public class ShopCarController {
 private final CartService cart;private final CurrentUser users;
 public ShopCarController(CartService cart,CurrentUser users){this.cart=cart;this.users=users;}
 public static class LegacyItem{public Integer productId;public String productName,type;public int quantity;}
 @PostMapping("/getshopcar") public List<Map<String,Object>> get(HttpSession session){return cart.list(users.require(session));}
 @PostMapping("/joinshopcar") public String add(@RequestBody LegacyItem input,HttpSession session){String owner=users.require(session);int id=input.productId!=null?input.productId:cart.resolveLegacy(input.productName,input.type);cart.add(owner,id,input.quantity);return "加入购物车成功";}
}
