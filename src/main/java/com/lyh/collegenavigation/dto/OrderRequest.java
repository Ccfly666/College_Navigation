package com.lyh.collegenavigation.dto;
import java.util.*;
public class OrderRequest {
 public String requestKey;
 public List<Item> items;
 public List<Long> cartIds;
 public static class Item {public int productId;public int quantity;public Item(){}public Item(int id,int quantity){this.productId=id;this.quantity=quantity;}}
}
