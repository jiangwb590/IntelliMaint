package com.llmops.knowledge.dto.mobile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 知识搜索结果 DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgeSearchResultDTO {
    private String id;
    private String title;
    private String content;
    private String source;
    private Double score;
    private String highlight;
}
