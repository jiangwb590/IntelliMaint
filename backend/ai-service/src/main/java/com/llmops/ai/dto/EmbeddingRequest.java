package com.llmops.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 向量化请求DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmbeddingRequest {

    /**
     * 输入文本
     */
    private List<String> inputs;

    /**
     * 模型名称
     */
    private String model = "text-embedding-v2";

    /**
     * 文本编码格式
     */
    private String encodingFormat = "float";

    /**
     * 向量维度（OpenAI text-embedding-3-* 支持）
     */
    private Integer dimensions;

    /**
     * 用户标识
     */
    private String user;
}
