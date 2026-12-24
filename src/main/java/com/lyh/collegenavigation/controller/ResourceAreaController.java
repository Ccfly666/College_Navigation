package com.lyh.collegenavigation.controller;
import com.lyh.collegenavigation.common.*;
import com.lyh.collegenavigation.dto.*;
import com.lyh.collegenavigation.entity.*;
import com.lyh.collegenavigation.service.CatalogService;
import org.springframework.web.bind.annotation.*;
@RestController
public class ResourceAreaController {
 private final CatalogService catalog;
 public ResourceAreaController(CatalogService catalog){this.catalog=catalog;}
 @PostMapping("/get_bookdata") public Result books(@RequestBody Book q){return Result.success(catalog.products(q,"书籍"));}
 @PostMapping("/get_classdata") public Result classes(@RequestBody Book q){return Result.success(catalog.products(q,"课程"));}
 @GetMapping("/api/catalog/products/{id}") public Result product(@PathVariable int id){return Result.success(catalog.product(id));}
 @PostMapping("/api/catalog/schools") public Result schools(@RequestBody PageRequest q){return Result.success(catalog.references(q,true));}
 @PostMapping("/api/catalog/majors") public Result majors(@RequestBody PageRequest q){return Result.success(catalog.references(q,false));}
}
