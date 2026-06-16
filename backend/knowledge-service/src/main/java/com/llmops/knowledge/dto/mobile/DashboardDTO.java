package com.llmops.knowledge.dto.mobile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * 移动端数据概览 DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DashboardDTO {

    /** OEE综合效率(%) */
    private Double oee;

    /** OEE环比变化 */
    private Double oeeChange;

    /** 设备在线率(%) */
    private Double onlineRate;

    /** 在线设备数 */
    private Integer onlineCount;

    /** 总设备数 */
    private Integer totalDevices;

    /** MTBF(小时) */
    private Double mtbf;

    /** MTBF变化 */
    private Double mtbfChange;

    /** MTTR(小时) */
    private Double mttr;

    /** MTTR变化 */
    private Double mttrChange;

    /** 计划外停机次数 */
    private Integer unplannedDowntime;

    /** 停机次数变化 */
    private Integer downtimeChange;

    /** AI拦截故障次数 */
    private Integer aiInterceptions;

    /** AI诊断准确率(%) */
    private Double aiAccuracy;

    /** OEE趋势数据 */
    private List<DataPoint> oeeTrend;

    /** 产线OEE对比 */
    private List<ZoneOee> zoneOeeList;

    /** 工单统计 */
    private WorkOrderStats workOrderStats;

    /** 关键设备状态 */
    private List<DeviceStatus> keyDevices;

    /** AI效益统计 */
    private AiBenefits aiBenefits;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DataPoint {
        private String label;
        private Double value;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ZoneOee {
        private String name;
        private Double value;
        private String color;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class WorkOrderStats {
        private Integer pending;
        private Integer inProgress;
        private Integer toVerify;
        private Integer completed;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DeviceStatus {
        private String id;
        private String name;
        private String dotColor;
        private String statusText;
        private Double oee;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AiBenefits {
        private Integer diagnosisCount;
        private Integer predictedFaults;
        private String avoidedLoss;
    }
}
