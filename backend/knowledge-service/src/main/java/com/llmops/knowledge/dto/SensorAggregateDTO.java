package com.llmops.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 传感器数据聚合DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SensorAggregateDTO {

    /**
     * 设备ID
     */
    private String equipmentId;

    /**
     * 传感器类型
     */
    private String sensorType;

    /**
     * 时间桶起始时间
     */
    private LocalDateTime bucket;

    /**
     * 平均值
     */
    private Double avgValue;

    /**
     * 最小值
     */
    private Double minValue;

    /**
     * 最大值
     */
    private Double maxValue;

    /**
     * 标准差
     */
    private Double stdValue;

    /**
     * 采样数量
     */
    private Long sampleCount;

    /**
     * 异常数量
     */
    private Long abnormalCount;

    /**
     * 健康评分
     */
    private Double healthScore;

    /**
     * 聚合间隔
     */
    public enum AggregateInterval {
        MINUTE_1("1min", "1 minute"),
        MINUTE_5("5min", "5 minutes"),
        MINUTE_15("15min", "15 minutes"),
        HOUR_1("1hour", "1 hour"),
        HOUR_6("6hour", "6 hours"),
        DAY_1("1day", "1 day");

        private final String code;
        private final String postgresInterval;

        AggregateInterval(String code, String postgresInterval) {
            this.code = code;
            this.postgresInterval = postgresInterval;
        }

        public String getCode() { return code; }
        public String getPostgresInterval() { return postgresInterval; }

        public static AggregateInterval fromCode(String code) {
            for (AggregateInterval interval : values()) {
                if (interval.code.equals(code)) {
                    return interval;
                }
            }
            return HOUR_1;
        }
    }

    /**
     * 传感器趋势数据
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SensorTrend {
        private String sensorType;
        private String sensorName;
        private String unit;
        private List<DataPoint> dataPoints;
        private Statistics statistics;
    }

    /**
     * 数据点
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DataPoint {
        private LocalDateTime timestamp;
        private Double value;
        private Boolean isAbnormal;
    }

    /**
     * 统计信息
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Statistics {
        private Double avg;
        private Double min;
        private Double max;
        private Double std;
        private Long count;
        private Long abnormalCount;
    }
}
