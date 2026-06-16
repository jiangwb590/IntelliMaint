package com.llmops.knowledge.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
public class TaskNotificationDTO {
    private UUID id;
    private UUID taskId;
    private UUID caseId;
    private String receiver;
    private String title;
    private String content;
    private String level;
    private String notificationType;
    private Boolean readFlag;
    private LocalDateTime createdAt;
}
