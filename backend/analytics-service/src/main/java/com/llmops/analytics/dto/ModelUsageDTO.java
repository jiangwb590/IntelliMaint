package com.llmops.analytics.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 模型使用统计
 */
@Data
@Builder
public class ModelUsageDTO {

    private List<ModelStats> modelStats;

    @Data
    @Builder
    public static class ModelStats {
        private String modelName;
        private Long callCount;
        private Long tokenTotal;
        private Double avgLatencyMs;
        private Double costEstimate;
        private Double percentage; // 使用占比
    }
}
