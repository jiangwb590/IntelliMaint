package com.llmops.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 根因分析(RCA)相关DTO
 */
public class RcaDTO {

    /**
     * FTA节点DTO
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FtaNodeData {
        private UUID id;
        private UUID parentId;
        private String nodeType;       // EVENT / AND_GATE / OR_GATE
        private String eventType;      // TOP_EVENT / INTERMEDIATE / BASIC_EVENT / UNDEVELOPED / EXTERNAL
        private String description;
        private Double probability;
        private Boolean isConfirmed;
        private String evidence;
        private Integer sortOrder;
        private List<FtaNodeData> children;
    }

    /**
     * 5-Why节点DTO
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FiveWhyNodeData {
        private Integer whyLevel;
        private String question;
        private String answer;
        private String evidence;
        private Boolean isRootCause;
        private String correctiveAction;
    }

    /**
     * RCA摘要
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RcaSummary {
        private UUID id;
        private UUID faultCaseId;
        private UUID equipmentId;
        private String title;
        private String analysisMethod;  // FTA / FIVE_WHY
        private String status;          // DRAFT / IN_PROGRESS / COMPLETED / VERIFIED
        private String topEvent;
        private String rootCause;
        private String analyst;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    /**
     * RCA详情（包含完整树/链）
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RcaDetail {
        private UUID id;
        private UUID faultCaseId;
        private UUID equipmentId;
        private String title;
        private String analysisMethod;
        private String status;
        private String topEvent;
        private FtaNodeData ftaTree;
        private List<FiveWhyNodeData> fiveWhyChain;
        private String rootCause;
        private String correctiveAction;
        private String preventiveAction;
        private String analyst;
        private String reviewer;
        private LocalDateTime reviewedAt;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    /**
     * 创建RCA请求
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateRcaRequest {
        private UUID faultCaseId;
        private UUID equipmentId;
        private String title;
        private String analysisMethod;  // FTA / FIVE_WHY
        private String topEvent;
    }

    /**
     * 更新FTA节点请求
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateFtaNodeRequest {
        private UUID rcaId;
        private FtaNodeData rootNode;
    }

    /**
     * 更新5-Why链请求
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateFiveWhyRequest {
        private UUID rcaId;
        private List<FiveWhyNodeData> chain;
    }

    /**
     * 完成RCA请求
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CompleteRcaRequest {
        private String rootCause;
        private String correctiveAction;
        private String preventiveAction;
    }
}
