package com.llmops.knowledge.dto;

import lombok.Data;

import java.util.UUID;

@Data
public class FaultCaseCreateRequestDTO {
    private UUID equipmentId;
    private UUID faultId;
    private UUID diagnosisRequestId;
    private String title;
    private String description;
    private String riskLevel;
}
