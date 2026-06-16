package com.llmops.ai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Map;

/**
 * AI模型配置
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "ai")
public class AIModelConfig {

    /**
     * 默认提供商
     */
    private String defaultProvider = "dashscope";

    /**
     * DashScope配置
     */
    private ProviderConfig dashscope;

    /**
     * OpenAI配置
     */
    private ProviderConfig openai;

    /**
     * Azure OpenAI配置
     */
    private ProviderConfig azure;

    /**
     * Ollama配置
     */
    private ProviderConfig ollama;

    @Data
    public static class ProviderConfig {
        private Boolean enabled = false;
        private String apiKey;
        private String baseUrl;
        private String endpoint;
        private String deploymentName;
        private List<ModelInfo> models;
    }

    @Data
    public static class ModelInfo {
        private String name;
        private String displayName;
        private String description;
        private Integer maxContextLength;
        private Boolean supportStreaming = true;
        private Boolean supportEmbedding = false;
    }
}
