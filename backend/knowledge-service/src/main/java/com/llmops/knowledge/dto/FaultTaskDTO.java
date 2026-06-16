package com.llmops.knowledge.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
public class FaultTaskDTO {
    private UUID id;
    private UUID faultCaseId;
    private String title;
    private String assignee;
    private LocalDateTime dueAt;
    private String priority;
    private String status;
    private LocalDateTime createdAt;
}
