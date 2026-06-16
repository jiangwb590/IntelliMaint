package com.llmops.ai.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 向量化响应DTO
 */
@Data
@Builder
public class EmbeddingResponse {

    /**
     * 响应ID
     */
    private String id;

    /**
     * 模型名称
     */
    private String model;

    /**
     * 向量列表
     */
    private List<Embedding> embeddings;

    /**
     * Token使用情况
     */
    private Usage usage;

    @Data
    @Builder
    public static class Embedding {
        private Integer index;
        private String object;
        private List<Float> embedding;
    }

    @Data
    @Builder
    public static class Usage {
        private Integer promptTokens;
        private Integer totalTokens;
    }
}
