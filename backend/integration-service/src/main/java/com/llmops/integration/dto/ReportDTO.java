package com.llmops.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 报表引擎相关DTO
 */
public class ReportDTO {

    // ==================== 模板 ====================

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TemplateSummary {
        private UUID id;
        private String name;
        private String templateCode;
        private String category;
        private String description;
        private String dataSource;
        private String format;
        private Boolean isSystem;
        private String createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TemplateDetail {
        private UUID id;
        private String name;
        private String templateCode;
        private String category;
        private String description;
        private String dataSource;
        private Map<String, Object> parametersSchema;
        private Map<String, Object> layoutConfig;
        private String format;
        private Boolean isSystem;
        private String createdAt;
        private String updatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateTemplateRequest {
        private String name;
        private String templateCode;
        private String category;
        private String description;
        private String dataSource;
        private Map<String, Object> parametersSchema;
        private Map<String, Object> layoutConfig;
        private String format;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateTemplateRequest {
        private String name;
        private String category;
        private String description;
        private String dataSource;
        private Map<String, Object> parametersSchema;
        private Map<String, Object> layoutConfig;
        private String format;
    }

    // ==================== 实例 ====================

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InstanceSummary {
        private UUID id;
        private UUID templateId;
        private String templateName;
        private String title;
        private String status;
        private String format;
        private String fileUrl;
        private Long fileSize;
        private String generatedByName;
        private Integer generationTimeMs;
        private String errorMessage;
        private String createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InstanceDetail {
        private UUID id;
        private UUID templateId;
        private String templateName;
        private String title;
        private Map<String, Object> parameters;
        private String status;
        private String format;
        private String fileUrl;
        private Long fileSize;
        private String generatedByName;
        private Integer generationTimeMs;
        private String errorMessage;
        private String createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GenerateReportRequest {
        private UUID templateId;
        private String title;
        private Map<String, Object> parameters;
        private String format; // Override template format if provided
    }

    // ==================== 调度 ====================

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ScheduleSummary {
        private UUID id;
        private UUID templateId;
        private String templateName;
        private String name;
        private String cronExpression;
        private String format;
        private Boolean enabled;
        private String lastRunAt;
        private String createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateScheduleRequest {
        private UUID templateId;
        private String name;
        private String cronExpression;
        private Map<String, Object> parameters;
        private List<Map<String, String>> recipients;
        private String format;
        private Boolean enabled;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateScheduleRequest {
        private String name;
        private String cronExpression;
        private Map<String, Object> parameters;
        private List<Map<String, String>> recipients;
        private String format;
        private Boolean enabled;
    }
}
