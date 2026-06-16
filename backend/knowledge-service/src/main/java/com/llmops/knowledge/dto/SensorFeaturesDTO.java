package com.llmops.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 传感器特征DTO
 * 用于预测模型的输入特征
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SensorFeaturesDTO {

    /**
     * 设备ID
     */
    private String equipmentId;

    /**
     * 设备编码
     */
    private String equipmentCode;

    /**
     * 各传感器类型的特征
     * key: sensorType, value: SingleSensorFeatures
     */
    private Map<String, SingleSensorFeatures> sensorFeatures;

    /**
     * 设备级特征
     */
    private EquipmentFeatures equipmentFeatures;

    /**
     * 单个传感器的特征
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SingleSensorFeatures {
        /**
         * 当前值
         */
        private Double currentValue;

        /**
         * 过去1小时均值
         */
        private Double mean1h;

        /**
         * 过去1小时标准差
         */
        private Double std1h;

        /**
         * 过去1小时最大值
         */
        private Double max1h;

        /**
         * 过去1小时最小值
         */
        private Double min1h;

        /**
         * 过去1小时范围
         */
        private Double range1h;

        /**
         * 趋势斜率
         */
        private Double trendSlope;

        /**
         * 趋势方向: rising, falling, stable
         */
        private String trendDirection;

        /**
         * 与阈值下限的距离比例
         */
        private Double distanceToMinRatio;

        /**
         * 与阈值上限的距离比例
         */
        private Double distanceToMaxRatio;

        /**
         * 是否接近阈值
         */
        private Boolean nearThreshold;

        /**
         * 过去24小时均值
         */
        private Double mean24h;

        /**
         * 过去24小时标准差
         */
        private Double std24h;

        /**
         * 单位
         */
        private String unit;

        /**
         * 阈值下限
         */
        private Double thresholdMin;

        /**
         * 阈值上限
         */
        private Double thresholdMax;
    }

    /**
     * 设备级特征
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EquipmentFeatures {
        /**
         * 设备运行天数
         */
        private Integer runningDays;

        /**
         * 历史故障次数
         */
        private Integer historicalFaults;

        /**
         * 最近30天故障次数
         */
        private Integer recentFaults30d;

        /**
         * 上次维护距今天数
         */
        private Integer daysSinceLastMaintenance;

        /**
         * 设备健康评分
         */
        private Integer healthScore;

        /**
         * 传感器数量
         */
        private Integer sensorCount;

        /**
         * 异常传感器数量
         */
        private Integer abnormalSensorCount;
    }
}
