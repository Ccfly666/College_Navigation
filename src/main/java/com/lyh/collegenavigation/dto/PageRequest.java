package com.lyh.collegenavigation.dto;
public class PageRequest {
    private int pageNum = 1;
    private int pageSize = 10;
    public int getPageNum() { return pageNum; }
    public void setPageNum(int value) { pageNum = Math.max(1, value); }
    public int getPageSize() { return pageSize; }
    public void setPageSize(int value) { pageSize = Math.min(100, Math.max(1, value)); }
}
