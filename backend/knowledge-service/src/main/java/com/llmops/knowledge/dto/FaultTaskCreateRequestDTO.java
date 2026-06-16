package com.llmops.knowledge.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class FaultTaskCreateRequestDTO {
    private String title;
    private String assignee;
    private LocalDateTime dueAt;
    private String priority;
}
