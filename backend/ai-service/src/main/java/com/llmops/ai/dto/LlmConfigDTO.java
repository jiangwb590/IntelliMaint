package com.llmops.ai.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * LLM 配置 DTO
 */
@Data
@Builder
public class LlmConfigDTO {

    private UUID id;
    private UUID workspaceId;
    private String provider;
    private String providerName;
    private String name;
    private String description;
    
    /**
     * API Key（创建时传入，返回时脱敏）
     */
    private String apiKey;
    
    /**
     * API Key 是否已配置
     */
    private Boolean hasApiKey;
    
    private String baseUrl;
    private String defaultModel;
    private String defaultEmbeddingModel;
    private Map<String, Object> extraConfig;
    private Boolean enabled;
    private Boolean isDefault;
    private String createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // ============ 提供商信息 ============

    /**
     * 支持的提供商列表
     */
    @Data
    @Builder
    public static class ProviderInfo {
        private String id;
        private String name;
        private String description;
        private Boolean requiresApiKey;
        private Boolean requiresBaseUrl;
        private String defaultBaseUrl;
        private String defaultModel;
        private String defaultEmbeddingModel;
        private java.util.List<String> supportedModels;
        private java.util.List<String> supportedEmbeddingModels;
    }
}
