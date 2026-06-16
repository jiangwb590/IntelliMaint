package com.llmops.workflow.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * 工作流执行日志 DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkflowExecutionLogDTO {

    private UUID id;
    private UUID executionId;
    private String nodeId;
    private String nodeType;
    private String nodeName;
    private String status;

    private Map<String, Object> inputs;
    private Map<String, Object> outputs;
    private Map<String, Object> errorInfo;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS")
    private LocalDateTime startedAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS")
    private LocalDateTime completedAt;

    private Long durationMs;
    private Integer retryCount;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
}
