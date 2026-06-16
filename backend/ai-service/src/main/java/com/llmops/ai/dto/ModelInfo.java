package com.llmops.ai.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 模型信息DTO
 */
@Data
@Builder
public class ModelInfo {

    /**
     * 提供商
     */
    private String provider;

    /**
     * 提供商显示名称
     */
    private String providerName;

    /**
     * 是否可用
     */
    private Boolean available;

    /**
     * 支持的模型列表
     */
    private List<Model> models;

    @Data
    @Builder
    public static class Model {
        /**
         * 模型ID
         */
        private String id;

        /**
         * 显示名称
         */
        private String name;

        /**
         * 描述
         */
        private String description;

        /**
         * 最大上下文长度
         */
        private Integer maxContextLength;

        /**
         * 是否支持流式输出
         */
        private Boolean supportStreaming;

        /**
         * 是否支持向量化
         */
        private Boolean supportEmbedding;
    }
}
