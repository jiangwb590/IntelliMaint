package com.llmops.knowledge.dto;

import lombok.Builder;
import lombok.Data;

import java.util.Map;
import java.util.UUID;

@Data
@Builder
public class ProcessRagSearchResultDTO {
    private UUID chunkId;
    private String content;
    private Double score;
    private String sourceType;
    private UUID sourceId;
    private UUID processDocumentId;
    private String title;
    private Map<String, Object> metadata;
}
