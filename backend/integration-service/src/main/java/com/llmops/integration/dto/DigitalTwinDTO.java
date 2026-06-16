package com.llmops.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

/**
 * 设备数字孪生相关DTO
 */
public class DigitalTwinDTO {

    /**
     * 传感器位置配置
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SensorPosition {
        private UUID id;
        private String sensorCode;
        private String sensorName;
        private String sensorType;
        private Double positionX;
        private Double positionY;
        private String zoneName;
        private Integer displayRadius;
        private Integer sortOrder;
    }

    /**
     * 传感器实时读数（带位置）
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SensorReadingWithPosition {
        private String sensorCode;
        private String sensorName;
        private String sensorType;
        private Double value;
        private String unit;
        private Double thresholdMin;
        private Double thresholdMax;
        private Boolean isAbnormal;
        private Double positionX;
        private Double positionY;
        private String zoneName;
        private Integer displayRadius;
    }

    /**
     * 设备数字孪生视图数据
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TwinViewData {
        private UUID equipmentId;
        private String equipmentName;
        private String equipmentCode;
        private Double healthScore;
        private String healthStatus;
        private List<SensorReadingWithPosition> sensors;
        private List<ZoneSummary> zones;
    }

    /**
     * 设备区域汇总
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ZoneSummary {
        private String zoneName;
        private int sensorCount;
        private int abnormalCount;
        private Double avgValue;
        private String status;  // NORMAL / WARNING / CRITICAL
    }

    /**
     * 批量设置传感器位置请求
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BatchPositionRequest {
        private UUID equipmentId;
        private List<SensorPosition> positions;
    }
}
