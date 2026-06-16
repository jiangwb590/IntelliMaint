package com.llmops.knowledge.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 嵌入响应DTO（本地副本，避免依赖ai-service）
 */
@Data
public class EmbeddingResponse {

    private List<Embedding> embeddings;
    private Integer totalTokens;
    private String errorMessage;

    @Data
    public static class Embedding {
        private List<Float> embedding;  // 与 ai-service 返回的字段名一致
        private Integer index;
    }
}
