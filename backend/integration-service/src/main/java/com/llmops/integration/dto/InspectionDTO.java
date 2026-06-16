package com.llmops.integration.dto;

import com.llmops.integration.entity.InspectionCheckpointEntity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 巡检相关DTO
 */
public class InspectionDTO {

    // ==================== 路线 ====================

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RouteSummary {
        private UUID id;
        private String name;
        private String routeCode;
        private String description;
        private String frequency;
        private String status;
        private Integer estimatedDurationMinutes;
        private Integer checkpointCount;
        private String createdBy;
        private String createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RouteDetail {
        private UUID id;
        private String name;
        private String routeCode;
        private String description;
        private String frequency;
        private String customCron;
        private String status;
        private Integer estimatedDurationMinutes;
        private String createdBy;
        private String createdAt;
        private List<CheckpointItem> checkpoints;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CheckpointItem {
        private UUID id;
        private Integer sequence;
        private UUID equipmentId;
        private String equipmentCode;
        private String equipmentName;
        private String location;
        private List<InspectionCheckpointEntity.CheckItem> checkItems;
        private Boolean requiresPhoto;
        private BigDecimal latitude;
        private BigDecimal longitude;
        private Integer geofenceRadius;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateRouteRequest {
        private String name;
        private String routeCode;
        private String description;
        private String frequency;
        private String customCron;
        private Integer estimatedDurationMinutes;
        private List<CreateCheckpointRequest> checkpoints;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateCheckpointRequest {
        private Integer sequence;
        private UUID equipmentId;
        private String equipmentCode;
        private String equipmentName;
        private String location;
        private List<Map<String, Object>> checkItems;
        private Boolean requiresPhoto;
        private BigDecimal latitude;
        private BigDecimal longitude;
        private Integer geofenceRadius;
    }

    // ==================== 记录 ====================

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecordSummary {
        private UUID id;
        private UUID routeId;
        private String routeName;
        private String inspectorName;
        private String status;
        private String startedAt;
        private String completedAt;
        private Integer totalCheckpoints;
        private Integer completedCheckpoints;
        private Integer abnormalCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecordDetail {
        private UUID id;
        private UUID routeId;
        private String routeName;
        private String inspectorName;
        private String status;
        private String startedAt;
        private String completedAt;
        private Integer totalCheckpoints;
        private Integer completedCheckpoints;
        private Integer abnormalCount;
        private List<CheckpointResultItem> results;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CheckpointResultItem {
        private UUID id;
        private UUID checkpointId;
        private Integer sequence;
        private String equipmentName;
        private String status;
        private List<Map<String, Object>> checkResults;
        private List<String> photos;
        private String remark;
        private Boolean geofencePassed;
        private UUID faultCaseId;
    }

    // ==================== 请求 ====================

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StartInspectionRequest {
        private UUID routeId;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CheckCheckpointRequest {
        private UUID checkpointId;
        private List<Map<String, Object>> checkResults;
        private List<String> photos;
        private String remark;
        private BigDecimal latitude;
        private BigDecimal longitude;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReportAbnormalRequest {
        private UUID checkpointId;
        private String abnormalDescription;
        private List<Map<String, Object>> checkResults;
        private List<String> photos;
        private BigDecimal latitude;
        private BigDecimal longitude;
        private String priority; // LOW/MEDIUM/HIGH/CRITICAL
    }
}
