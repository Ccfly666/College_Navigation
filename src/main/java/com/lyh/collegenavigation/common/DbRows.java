package com.lyh.collegenavigation.common;
import java.util.*;
public final class DbRows {
 private DbRows(){}
 public static Map<String,Object> lower(Map<String,Object> row){Map<String,Object> out=new LinkedHashMap<>();row.forEach((k,v)->out.put(k.toLowerCase(Locale.ROOT),v));return out;}
 public static long number(Map<String,Object> row,String key){return ((Number)row.get(key)).longValue();}
}
