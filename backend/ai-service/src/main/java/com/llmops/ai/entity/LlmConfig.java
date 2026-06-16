package com.llmops.ai.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * LLM 配置实体
 * 工作空间级别的 LLM 提供商配置
 */
@Data
@Entity
@Table(name = "llm_config", indexes = {
        @Index(name = "idx_llm_config_workspace", columnList = "workspace_id"),
        @Index(name = "idx_llm_config_workspace_provider", columnList = "workspace_id, provider", unique = true)
})
public class LlmConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /**
     * 工作空间 ID
     */
    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    /**
     * 提供商类型: dashscope, openai, ollama, azure
     */
    @Column(nullable = false, length = 50)
    private String provider;

    /**
     * 提供商显示名称
     */
    @Column(name = "provider_name", length = 100)
    private String providerName;

    /**
     * API Key（加密存储）
     */
    @Column(name = "api_key", length = 500)
    private String apiKey;

    /**
     * API 基础 URL（可选，用于自定义端点）
     */
    @Column(name = "base_url", length = 500)
    private String baseUrl;

    /**
     * 默认模型
     */
    @Column(name = "default_model", length = 100)
    private String defaultModel;

    /**
     * 默认嵌入模型
     */
    @Column(name = "default_embedding_model", length = 100)
    private String defaultEmbeddingModel;

    /**
     * 额外配置（JSON 格式）
     * 可存储：deploymentName, apiVersion, 代理设置等
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> extraConfig;

    /**
     * 是否启用
     */
    @Column(nullable = false)
    private Boolean enabled = true;

    /**
     * 是否为工作空间的默认提供商
     */
    @Column(name = "is_default")
    private Boolean isDefault = false;

    /**
     * 配置名称（便于用户识别）
     */
    @Column(length = 100)
    private String name;

    /**
     * 配置描述
     */
    @Column(length = 500)
    private String description;

    /**
     * 创建者 ID
     */
    @Column(name = "created_by")
    private String createdBy;

    /**
     * 创建时间
     */
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
