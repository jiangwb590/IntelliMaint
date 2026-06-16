package com.llmops.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;
import java.util.UUID;

/**
 * 搜索结果DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SearchResultDTO {

    private UUID id;
    private UUID documentId;
    private UUID knowledgeBaseId;
    private String documentName;
    private String content;
    private Integer chunkIndex;
    private Map<String, Object> metadata;

    /**
     * 相似度分数
     */
    private Double score;

    /**
     * 向量相似度分数
     */
    private Double vectorScore;

    /**
     * 文本匹配分数
     */
    private Double textScore;
}
