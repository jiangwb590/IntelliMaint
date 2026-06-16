package com.llmops.knowledge.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 嵌入请求DTO（本地副本，避免依赖ai-service）
 */
@Data
public class EmbeddingRequest {

    private String model;
    private List<String> inputs;
}
