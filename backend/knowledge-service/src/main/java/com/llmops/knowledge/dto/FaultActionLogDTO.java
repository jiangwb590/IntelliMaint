package com.llmops.knowledge.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
public class FaultActionLogDTO {
    private UUID id;
    private UUID faultCaseId;
    private String action;
    private String fromStatus;
    private String toStatus;
    private String operatorId;
    private String remark;
    private String sourceType;
    private UUID sourceId;
    private LocalDateTime occurredAt;
    private String displayText;
    private String icon;
}
