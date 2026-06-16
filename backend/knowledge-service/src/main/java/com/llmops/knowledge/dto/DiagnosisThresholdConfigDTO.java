package com.llmops.knowledge.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
public class DiagnosisThresholdConfigDTO {

    private UUID id;
    private UUID workspaceId;
    private String faultType;
    private BigDecimal autoExecuteThreshold;
    private BigDecimal humanApprovalThreshold;
    private String description;
    private LocalDateTime updatedAt;
}
