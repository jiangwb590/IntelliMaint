package com.llmops.analytics.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 插件使用统计DTO
 */
@Data
@Builder
public class PluginUsageDTO {

    /** 插件使用统计列表 */
    private List<PluginStats> plugins;

    /** 总调用次数 */
    private Long totalCalls;

    /** 平均成功率 */
    private Double avgSuccessRate;

    /**
     * 插件统计
     */
    @Data
    @Builder
    public static class PluginStats {
        /** 插件ID */
        private String pluginId;

        /** 插件名称 */
        private String pluginName;

        /** 调用次数 */
        private Long callCount;

        /** 成功次数 */
        private Long successCount;

        /** 失败次数 */
        private Long failureCount;

        /** 成功率(百分比) */
        private Double successRate;

        /** 平均响应时间(毫秒) */
        private Long avgResponseTimeMs;

        /** 占比(百分比) */
        private Double percentage;
    }
}