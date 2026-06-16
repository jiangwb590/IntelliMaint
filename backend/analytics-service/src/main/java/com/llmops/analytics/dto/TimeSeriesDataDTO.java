package com.llmops.analytics.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * 时间序列数据
 */
@Data
@Builder
public class TimeSeriesDataDTO {

    private List<DataPoint> data;

    @Data
    @Builder
    public static class DataPoint {
        private LocalDate date;
        private Long value;
        private String label;
    }
}
