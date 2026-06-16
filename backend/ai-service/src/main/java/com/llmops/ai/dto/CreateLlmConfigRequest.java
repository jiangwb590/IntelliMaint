package com.llmops.ai.dto;

import lombok.Data;

import java.util.Map;

/**
 * 创建/更新 LLM 配置请求
 */
@Data
public class CreateLlmConfigRequest {

    /**
     * 提供商类型: dashscope, openai, ollama, azure
     */
    private String provider;

    /**
     * 配置名称
     */
    private String name;

    /**
     * 配置描述
     */
    private String description;

    /**
     * API Key
     */
    private String apiKey;

    /**
     * 基础 URL（可选）
     */
    private String baseUrl;

    /**
     * 默认模型
     */
    private String defaultModel;

    /**
     * 默认嵌入模型
     */
    private String defaultEmbeddingModel;

    /**
     * 额外配置
     */
    private Map<String, Object> extraConfig;

    /**
     * 是否启用
     */
    private Boolean enabled = true;

    /**
     * 是否设为默认
     */
    private Boolean isDefault = false;
}
