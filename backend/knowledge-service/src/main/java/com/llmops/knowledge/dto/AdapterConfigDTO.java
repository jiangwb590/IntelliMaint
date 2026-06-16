package com.llmops.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 适配器配置DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdapterConfigDTO {

    /**
     * 配置ID
     */
    private String id;

    /**
     * 适配器类型
     */
    private String adapterType;

    /**
     * 配置名称
     */
    private String name;

    /**
     * 配置描述
     */
    private String description;

    /**
     * 是否启用
     */
    private Boolean enabled;

    /**
     * 数据采集间隔（秒）
     */
    private Integer pollIntervalSeconds;

    /**
     * 配置详情
     */
    private Map<String, Object> config;

    /**
     * 运行状态
     */
    private String status;

    /**
     * 最后运行时间
     */
    private LocalDateTime lastRunTime;

    /**
     * 最后错误信息
     */
    private String lastError;

    /**
     * 创建人
     */
    private String createdBy;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;
}
