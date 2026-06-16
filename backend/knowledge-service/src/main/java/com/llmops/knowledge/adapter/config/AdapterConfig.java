package com.llmops.knowledge.adapter.config;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.Map;

/**
 * 适配器配置基类
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public abstract class AdapterConfig {

    /**
     * 配置ID
     */
    private String configId;

    /**
     * 适配器类型
     */
    private String adapterType;

    /**
     * 配置名称
     */
    private String name;

    /**
     * 工作空间ID
     */
    private String workspaceId;

    /**
     * 是否启用
     */
    private Boolean enabled;

    /**
     * 数据采集间隔（秒），适用于拉取型适配器
     */
    private Integer pollIntervalSeconds;

    /**
     * 重试次数
     */
    private Integer retryCount;

    /**
     * 重试间隔（秒）
     */
    private Integer retryIntervalSeconds;

    /**
     * 扩展配置（JSON格式存储额外参数）
     */
    private Map<String, Object> extendedConfig;

    /**
     * 验证配置有效性
     */
    public abstract void validate() throws ConfigValidationException;
}
