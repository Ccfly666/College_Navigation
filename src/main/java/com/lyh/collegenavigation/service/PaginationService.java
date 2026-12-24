package com.lyh.collegenavigation.service;
import com.lyh.collegenavigation.dto.PageRequest;
import com.lyh.collegenavigation.common.PageResult;
import com.github.pagehelper.PageHelper;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.function.Supplier;
@Service
public class PaginationService {
    public <T> PageResult<T> query(PageRequest request, Supplier<List<T>> query) {
        try {
            PageHelper.startPage(request.getPageNum(), request.getPageSize());
            return new PageResult<>(query.get());
        } finally { PageHelper.clearPage(); }
    }
}
