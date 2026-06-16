package com.llmops.knowledge.dto.mobile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

/**
 * 扫码结果 DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScanResultDTO {

    /**
     * 扫码类型: EQUIPMENT(设备), LOCATION(位置), SPARE_PART(备件)
     */
    private String scanType;

    /**
     * 设备信息（扫码类型为 EQUIPMENT 时返回）
     */
    private EquipmentInfo equipment;

    /**
     * 快捷操作列表
     */
    private List<QuickAction> quickActions;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EquipmentInfo {
        private UUID id;
        private String code;
        private String name;
        private String model;
        private String department;
        private String location;
        private String status;
        private String imageUrl;
        
        /**
         * 最近故障次数（30天）
         */
        private Integer recentFaultCount;
        
        /**
         * 健康度评分 (0-100)
         */
        private Integer healthScore;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QuickAction {
        private String action;      // REPAIR, VIEW_SOP, VIEW_HISTORY, CHECK
        private String label;       // 显示文本
        private String icon;        // 图标名称
        private String targetUrl;   // 跳转地址
    }
}
