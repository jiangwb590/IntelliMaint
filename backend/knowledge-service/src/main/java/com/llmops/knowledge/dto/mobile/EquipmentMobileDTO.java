package com.llmops.knowledge.dto.mobile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 设备移动端详情 DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EquipmentMobileDTO {
    private String id;
    private String code;
    private String name;
    private String model;
    private String manufacturer;
    private String department;
    private String location;
    private String status;
    private String installDate;
    private String lastMaintenanceDate;
    private String nextMaintenanceDate;
    private Integer healthScore;
    private Integer totalFaultCount;
    private Integer recentFaultCount;
    private String imageUrl;
    private EquipmentSpec specs;
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EquipmentSpec {
        private String power;
        private String voltage;
        private String weight;
        private String dimensions;
        private String other;
    }
}
