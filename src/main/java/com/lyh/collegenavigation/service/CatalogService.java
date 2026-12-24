package com.lyh.collegenavigation.service;
import com.lyh.collegenavigation.common.*;
import com.lyh.collegenavigation.dto.*;
import com.lyh.collegenavigation.entity.*;
import com.lyh.collegenavigation.mapper.CatalogMapper;
import com.lyh.collegenavigation.cache.QueryCache;
import com.lyh.collegenavigation.common.DbRows;
import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.stereotype.Service;
import java.util.*;
import java.time.Duration;
@Service
public class CatalogService {
 private final CatalogMapper mapper;private final PaginationService pagination;private final QueryCache cache;
 private static final TypeReference<PageResult<Map<String,Object>>> PAGE=new TypeReference<PageResult<Map<String,Object>>>(){};
 public CatalogService(CatalogMapper mapper,PaginationService pagination,QueryCache cache){this.mapper=mapper;this.pagination=pagination;this.cache=cache;}
 public PageResult<Map<String,Object>> products(Book q,String type){return cache.get("catalog",Arrays.asList(type,q.getFlag(),q.getName(),q.getCategory(),q.getPageNum(),q.getPageSize()),PAGE,Duration.ofMinutes(5),()->pagination.query(q,()->lower(mapper.products(type,q.getFlag(),q.getName(),q.getCategory()))));}
 public Map<String,Object> product(int id){if(id<1)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"无效商品编号");return cache.get("catalog",Arrays.asList("detail",id),new TypeReference<Map<String,Object>>(){},Duration.ofMinutes(5),()->{Map<String,Object> row=mapper.product(id);return row==null?null:DbRows.lower(row);});}
 public PageResult<Map<String,Object>> references(PageRequest q,boolean school){return cache.get("reference",Arrays.asList("gaokao-20261210-supplement-v3",school,q.getPageNum(),q.getPageSize()),PAGE,Duration.ofHours(6),()->pagination.query(q,()->lower(school?mapper.schools():mapper.majors())));}
 private static List<Map<String,Object>> lower(List<Map<String,Object>> rows){rows.replaceAll(DbRows::lower);return rows;}
}
