package com.llmops.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 多智能体编排 DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MultiAgentOrchestrationDTO {

    private UUID id;
    private UUID workspaceId;
    private String name;
    private String description;
    private String mode;
    private List<AgentConfigDTO> agents;
    private Map<String, Object> loopConfig;
    private String systemPrompt;
    private String welcomeMessage;
    private UUID appId;
    private String publishToken;
    private String status;
    private String createdBy;
    private LocalDateTime publishedAt;
    private Map<String, Object> metadata;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AgentConfigDTO {
        private String name;
        private String instruction;
        private List<String> tools;
        private Map<String, Object> metadata;
    }
}
