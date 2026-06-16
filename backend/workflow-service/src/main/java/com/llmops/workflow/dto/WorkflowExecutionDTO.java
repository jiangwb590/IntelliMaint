package com.llmops.workflow.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 工作流执行记录 DTO
 */
@Data
@Builder
public class WorkflowExecutionDTO {

    private UUID id;
    private UUID workflowId;
    private String status;
    private Map<String, Object> inputs;
    private Map<String, Object> outputs;
    private Object executionLog;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private Long durationMs;
    private String errorMessage;
    private UUID triggeredBy;

    /** 当前正在执行的节点 ID */
    private String currentNode;

    /** 执行进度 0-100 */
    private Integer progress;

    /** 是否可回滚 */
    private Boolean canRollback;

    /** 节点执行步骤列表（用于时间线展示） */
    private List<Map<String, Object>> checkpoints;
}