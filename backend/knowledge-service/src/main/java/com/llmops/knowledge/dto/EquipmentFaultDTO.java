package com.llmops.knowledge.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
public class EquipmentFaultDTO {
    private UUID id;
    private UUID equipmentId;
    private String title;
    private String description;
    private String faultType;
    private String severity;
    private LocalDateTime occurredAt;
    private LocalDateTime resolvedAt;
    private String solution;
    private String status;
}
