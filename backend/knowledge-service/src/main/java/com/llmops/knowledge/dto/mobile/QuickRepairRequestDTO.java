package com.llmops.knowledge.dto.mobile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

/**
 * 快速报修请求 DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuickRepairRequestDTO {

    /**
     * 设备ID（扫码报修时使用）
     */
    private UUID equipmentId;

    /**
     * 设备编码（手动输入时使用）
     */
    private String equipmentCode;

    /**
     * 故障标题
     */
    private String title;

    /**
     * 故障描述
     */
    private String description;

    /**
     * 故障类型
     */
    private String faultType;

    /**
     * 紧急程度: LOW, MEDIUM, HIGH, URGENT
     */
    private String urgency;

    /**
     * 照片URL列表
     */
    private List<String> photoUrls;

    /**
     * 语音描述URL
     */
    private String voiceUrl;

    /**
     * GPS 位置
     */
    private GpsLocation location;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GpsLocation {
        private Double latitude;
        private Double longitude;
        private String address;
    }
}
