package com.llmops.knowledge.dto;

import lombok.Data;

import java.util.UUID;

@Data
public class FaultRagSearchRequest {
    private String query;
    private UUID equipmentId;
    private Integer topK = 5;
    private String searchType = "hybrid";
}
