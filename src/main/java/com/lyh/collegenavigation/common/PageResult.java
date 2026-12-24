package com.lyh.collegenavigation.common;
import com.github.pagehelper.PageInfo;
import java.util.List;
public class PageResult<T> {
    private final List<T> records;
    private final long total;
    private final int pageNum, pageSize, pages;
    public PageResult(List<T> rows) {
        PageInfo<T> info = new PageInfo<>(rows);
        records = rows; total = info.getTotal(); pageNum = info.getPageNum();
        pageSize = info.getPageSize(); pages = info.getPages();
    }
    @com.fasterxml.jackson.annotation.JsonCreator
    public PageResult(@com.fasterxml.jackson.annotation.JsonProperty("records") List<T> records,
      @com.fasterxml.jackson.annotation.JsonProperty("total") long total,
      @com.fasterxml.jackson.annotation.JsonProperty("pageNum") int pageNum,
      @com.fasterxml.jackson.annotation.JsonProperty("pageSize") int pageSize,
      @com.fasterxml.jackson.annotation.JsonProperty("pages") int pages) {
      this.records=records;this.total=total;this.pageNum=pageNum;this.pageSize=pageSize;this.pages=pages;
    }
    public List<T> getRecords() { return records; }
    public long getTotal() { return total; }
    public int getPageNum() { return pageNum; }
    public int getPageSize() { return pageSize; }
    public int getPages() { return pages; }
}
