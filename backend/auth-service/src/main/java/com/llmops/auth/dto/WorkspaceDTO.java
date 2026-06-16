package com.llmops.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * 工作空间DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkspaceDTO {

    private UUID id;
    private String name;
    private UUID ownerId;
    private Map<String, Object> settings;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
