package com.llmops.knowledge.dto.mobile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 移动端效能报表 DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MobileReportDTO {

    /** 月度OEE趋势 */
    private List<MonthlyOee> monthlyOee;

    /** 产线对比 */
    private List<WorkshopComparison> workshops;

    /** TOP5设备 */
    private List<DeviceRank> topDevices;

    /** BOTTOM5设备 */
    private List<DeviceRank> bottomDevices;

    /** 故障分布 */
    private List<FaultDistribution> faultDist;

    /** 报告周期 */
    private String period;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class MonthlyOee {
        private String month;
        private Double value;
        private Double pct;
        private String color;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class WorkshopComparison {
        private String name;
        private Double prev;
        private Double curr;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder(toBuilder = true)
    public static class DeviceRank {
        private String id;
        private String name;
        private Double oee;
        private String rankColor;
        private String valColor;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class FaultDistribution {
        private String name;
        private Double pct;
        private String color;
    }
}
