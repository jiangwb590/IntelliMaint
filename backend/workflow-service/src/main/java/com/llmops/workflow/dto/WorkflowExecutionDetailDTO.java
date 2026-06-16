package com.llmops.workflow.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 工作流执行详情 DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkflowExecutionDetailDTO {

    private UUID id;
    private UUID workflowId;
    private String workflowName;
    private String status;
    private String triggerType;

    private Map<String, Object> inputs;
    private Map<String, Object> outputs;
    private Map<String, Object> nodeStates;

    private Long totalDurationMs;
    private Integer nodeCount;
    private Integer completedNodes;
    private Integer failedNodes;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startedAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime completedAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    // 执行日志
    private List<WorkflowExecutionLogDTO> logs;

    // 执行路径
    private List<WorkflowExecutionTraceDTO> traces;

    // 可视化数据
    private ExecutionVisualization visualization;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ExecutionVisualization {
        private String type; // flow, timeline, graph
        private List<NodeVisualization> nodes;
        private List<EdgeVisualization> edges;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class NodeVisualization {
        private String id;
        private String type;
        private String label;
        private String status;
        private Long durationMs;
        private Map<String, Object> position;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class EdgeVisualization {
        private String id;
        private String source;
        private String target;
        private String status; // active, inactive
    }
}
