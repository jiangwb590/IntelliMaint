package com.llmops.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 工作空间用户DTO（含角色信息）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkspaceUserDTO {

    private String id;
    private String username;
    private String email;
    private String avatarUrl;
    private String status;
    private String role;
    private String workspaceId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
