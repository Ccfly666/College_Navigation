package com.lyh.collegenavigation.service;

import com.lyh.collegenavigation.entity.NewTestScore;
import com.lyh.collegenavigation.entity.NewTestScore33;
import java.util.*;

/** Align every province to the same chronological year axis, leaving absent values null. */
public final class HistoricalScoreSeries {
    private HistoricalScoreSeries(){}
    public static NewTestScore33 align(List<NewTestScore> rows) {
        SortedSet<String> years=new TreeSet<>();
        Map<String,Map<String,Float>> values=new LinkedHashMap<>();
        for(NewTestScore row:rows){
            if(row.getYear()==null||row.getProvince()==null)continue;
            years.add(row.getYear());
            values.computeIfAbsent(row.getProvince(),key->new HashMap<>()).put(row.getYear(),row.getScore());
        }
        NewTestScore33 result=new NewTestScore33();result.getYear().addAll(years);result.getProvince().addAll(values.keySet());
        List<List<Float>> series=Arrays.asList(result.getScore0(),result.getScore1(),result.getScore2(),result.getScore3(),result.getScore4());
        if(values.size()>series.size())throw new IllegalStateException("历史3+3统计省份超出既有图表结构");
        int index=0;for(Map<String,Float> province:values.values()){
            List<Float> data=series.get(index++);for(String year:years)data.add(province.get(year));
        }
        return result;
    }
}
