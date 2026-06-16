package com.llmops.knowledge.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 阿里百炼 DashScope 配置
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "ai.dashscope")
public class DashScopeConfig {

    /**
     * API Key
     */
    private String apiKey;

    /**
     * Embedding模型名称
     */
    private String embeddingModel = "text-embedding-v2";

    /**
     * Base URL
     */
    private String baseUrl = "https://dashscope.aliyuncs.com/api/v1";
}
