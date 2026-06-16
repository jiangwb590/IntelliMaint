package com.llmops.knowledge.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
public class FaultCaseDTO {
    private UUID id;
    private UUID workspaceId;
    private UUID equipmentId;
    private UUID diagnosisRequestId;
    private String title;
    private String description;
    private String status;
    private String riskLevel;
    private Integer sopProgress;
    private List<Map<String, Object>> sopSteps;
    private List<String> recommendedParts;
    private List<Map<String, Object>> citations;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<FaultTaskDTO> tasks;

    // 工作流相关
    private UUID workflowExecutionId;
    private String workflowExecutionStatus;

    // 诊断相关
    private BigDecimal diagnosisConfidence;
    private String diagnosisExplanation;
    private String agentCallChain;
    private Integer diagnosisRating;
}
