package com.llmops.knowledge.dto;

import lombok.Data;

import java.util.UUID;

@Data
public class ProcessRagSearchRequest {
    private String query;
    private UUID processDocumentId;
    private Integer topK = 5;
    private String searchType = "hybrid";
}
