package com.lyh.collegenavigation.service;

import com.lyh.collegenavigation.entity.MajorRate;
import com.lyh.collegenavigation.entity.NewTestScore33;
import com.lyh.collegenavigation.entity.ProvinceTestNumb;
import com.lyh.collegenavigation.entity.TenYearsTestNumb;
import com.lyh.collegenavigation.mapper.MajorCanSelectRateMapper;
import com.lyh.collegenavigation.mapper.MajorRateMapper;
import com.lyh.collegenavigation.mapper.NewTestScore321Mapper;
import com.lyh.collegenavigation.mapper.NewTestScore33Mapper;
import com.lyh.collegenavigation.mapper.ProvinceTestMapper;
import com.lyh.collegenavigation.mapper.TenYearsTestNumbMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
public class HomeStatisticsService {
    private final ProvinceTestMapper provinceTestmapper;
    private final TenYearsTestNumbMapper tenYearsTestNumbMapper;
    private final MajorRateMapper majorRateMapper;
    private final MajorCanSelectRateMapper majorCanSelectRateMapper;
    private final NewTestScore33Mapper newTestScore33Mapper;
    private final NewTestScore321Mapper newTestScore321Mapper;

    public HomeStatisticsService(ProvinceTestMapper provinceTestmapper,
                                 TenYearsTestNumbMapper tenYearsTestNumbMapper,
                                 MajorRateMapper majorRateMapper,
                                 MajorCanSelectRateMapper majorCanSelectRateMapper,
                                 NewTestScore33Mapper newTestScore33Mapper,
                                 NewTestScore321Mapper newTestScore321Mapper) {
        this.provinceTestmapper = provinceTestmapper;
        this.tenYearsTestNumbMapper = tenYearsTestNumbMapper;
        this.majorRateMapper = majorRateMapper;
        this.majorCanSelectRateMapper = majorCanSelectRateMapper;
        this.newTestScore33Mapper = newTestScore33Mapper;
        this.newTestScore321Mapper = newTestScore321Mapper;
    }

    public List<ProvinceTestNumb> provincePopulation() {
        return provinceTestmapper.outdata();
    }

    public List<TenYearsTestNumb> tenYearPopulation() {
        return tenYearsTestNumbMapper.outdata();
    }

    public List<MajorRate> majorRate() {
        return majorRateMapper.outdata();
    }

    public List<MajorRate> majorSelectRate() {
        return majorCanSelectRateMapper.outdata();
    }

    public NewTestScore33 newTestScore33() {
        return HistoricalScoreSeries.align(newTestScore33Mapper.outdata());
    }

    public String oldTestScoreJson() throws IOException {
        ClassPathResource resource = new ClassPathResource("static/data/life-expectancy-table.json");
        try (InputStream input = resource.getInputStream()) {
            return StreamUtils.copyToString(input, StandardCharsets.UTF_8);
        }
    }
}
