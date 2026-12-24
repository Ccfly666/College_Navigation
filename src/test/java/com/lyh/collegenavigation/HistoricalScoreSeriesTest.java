package com.lyh.collegenavigation;
import com.lyh.collegenavigation.common.*;
import com.lyh.collegenavigation.dto.*;
import com.lyh.collegenavigation.entity.*;
import com.lyh.collegenavigation.service.HistoricalScoreSeries;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class HistoricalScoreSeriesTest {
 @Test void shuffledProvinceYearsStayAlignedAndMissingYearIsNull(){
  NewTestScore33 result=HistoricalScoreSeries.align(Arrays.asList(new NewTestScore("2024","北京",440f),new NewTestScore("2020","天津",476f),new NewTestScore("2021","北京",400f),new NewTestScore("2020","北京",436f)));
  assertEquals(Arrays.asList("2020","2021","2024"),result.getYear());assertEquals(Arrays.asList("北京","天津"),result.getProvince());assertEquals(Arrays.asList(436f,400f,440f),result.getScore0());assertEquals(Arrays.asList(476f,null,null),result.getScore1());
 }
 @Test void emptyRowsProduceEmptyAxes(){NewTestScore33 result=HistoricalScoreSeries.align(Collections.emptyList());assertTrue(result.getYear().isEmpty());assertTrue(result.getScore0().isEmpty());}
}
