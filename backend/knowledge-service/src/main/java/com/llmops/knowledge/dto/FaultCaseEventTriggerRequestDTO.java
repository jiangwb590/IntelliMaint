package com.llmops.knowledge.dto;

import lombok.Data;

import java.util.UUID;

@Data
public class FaultCaseEventTriggerRequestDTO {
 private UUID equipmentId;
 private String alarmCode;
 private String alarmMessage;
 private String severity;
 private String sourceSystem;
 private String eventType;
}
