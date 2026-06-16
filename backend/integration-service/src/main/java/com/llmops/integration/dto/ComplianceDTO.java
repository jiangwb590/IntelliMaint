package com.llmops.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 合规审计相关DTO
 */
public class ComplianceDTO {

    // ==================== 条款 ====================

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ClauseItem {
        private UUID id;
        private String clauseNumber;
        private String title;
        private String description;
        private String category;
        private Boolean isRequired;
        private Integer maxScore;
        private Integer sortOrder;
    }

    // ==================== 审计 ====================

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AuditSummary {
        private UUID id;
        private String auditName;
        private String status;
        private String auditDate;
        private String auditorName;
        private Integer overallScore;
        private Integer totalClauses;
        private Integer compliantClauses;
        private Integer nonCompliantClauses;
        private Integer partialClauses;
        private Integer notAssessedClauses;
        private String createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AuditDetail {
        private UUID id;
        private String auditName;
        private String status;
        private String auditDate;
        private String auditorName;
        private Integer overallScore;
        private Integer totalClauses;
        private Integer compliantClauses;
        private Integer nonCompliantClauses;
        private Integer partialClauses;
        private Integer notAssessedClauses;
        private String summary;
        private List<AssessmentItem> assessments;
        private String createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateAuditRequest {
        private String auditName;
        private String auditDate;
        private String auditorName;
    }

    // ==================== 评估 ====================

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AssessmentItem {
        private UUID id;
        private UUID clauseId;
        private String clauseNumber;
        private String clauseTitle;
        private String category;
        private String result;
        private Integer score;
        private Integer maxScore;
        private String evidence;
        private String gap;
        private String improvementAction;
        private String assessedByName;
        private String assessedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AssessClauseRequest {
        private UUID clauseId;
        private String result;
        private Integer score;
        private String evidence;
        private String gap;
        private String improvementAction;
    }

    @Data
    public static class StartAuditRequest {
        // No fields needed - creates assessments for all clauses in workspace
    }
}
