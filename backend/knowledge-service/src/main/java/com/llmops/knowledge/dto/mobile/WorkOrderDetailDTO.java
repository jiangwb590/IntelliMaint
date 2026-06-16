package com.llmops.knowledge.dto.mobile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 工单详情 DTO（移动端）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkOrderDetailDTO {

    private UUID id;
    private String caseNumber;
    private String title;
    private String description;
    private String status;
    private String statusText;
    private String riskLevel;
    private LocalDateTime createdAt;
    private LocalDateTime dueAt;

    // 设备信息
    private EquipmentInfo equipment;

    // 诊断信息
    private DiagnosisInfo diagnosis;

    // SOP 步骤
    private List<SopStepMobileDTO> sopSteps;

    // 处理记录
    private List<ActionLogDTO> actionLogs;

    // 关联任务
    private List<TaskDTO> tasks;

    // 备件推荐
    private List<SparePartDTO> recommendedParts;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EquipmentInfo {
        private UUID id;
        private String code;
        private String name;
        private String model;
        private String location;
        private String department;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DiagnosisInfo {
        private Double confidence;
        private String explanation;
        private String workflowExecutionId;
        private String workflowStatus;
        private List<AgentSummary> agentSummaries;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AgentSummary {
        private String agentName;
        private String displayName;
        private String conclusion;
        private Double confidence;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ActionLogDTO {
        private String action;
        private String displayText;
        private String operatorName;
        private LocalDateTime occurredAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TaskDTO {
        private UUID id;
        private String title;
        private String assignee;
        private String status;
        private LocalDateTime dueAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SparePartDTO {
        private String partNumber;
        private String name;
        private String specification;
        private Integer quantity;
        private String location;
    }
}
