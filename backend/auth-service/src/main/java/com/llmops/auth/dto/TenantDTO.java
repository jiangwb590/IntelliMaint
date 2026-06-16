package com.llmops.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 多租户相关DTO
 */
public class TenantDTO {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TenantSummary {
        private UUID id;
        private String name;
        private String tenantCode;
        private UUID parentId;
        private String parentName;
        private String tier;
        private String status;
        private String contactName;
        private String industry;
        private Integer childCount;
        private Integer workspaceCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TenantDetail {
        private UUID id;
        private String name;
        private String tenantCode;
        private UUID parentId;
        private String parentName;
        private String tier;
        private String status;
        private String contactName;
        private String contactEmail;
        private String contactPhone;
        private String industry;
        private String address;
        private Map<String, Object> settings;
        private String licenseKey;
        private String licenseExpiresAt;
        private QuotaInfo quota;
        private List<TenantSummary> children;
        private List<WorkspaceInfo> workspaces;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateTenantRequest {
        private String name;
        private String tenantCode;
        private UUID parentId;
        private String tier;
        private String contactName;
        private String contactEmail;
        private String contactPhone;
        private String industry;
        private String address;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateTenantRequest {
        private String name;
        private String status;
        private String contactName;
        private String contactEmail;
        private String contactPhone;
        private String industry;
        private String address;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QuotaInfo {
        private UUID tenantId;
        private Integer maxWorkspaces;
        private Integer maxUsers;
        private Integer maxEquipment;
        private Integer maxStorageMb;
        private Integer maxApiCallsPerDay;
        private Integer currentWorkspaces;
        private Integer currentUsers;
        private Integer currentEquipment;
        private Integer currentStorageMb;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateQuotaRequest {
        private Integer maxWorkspaces;
        private Integer maxUsers;
        private Integer maxEquipment;
        private Integer maxStorageMb;
        private Integer maxApiCallsPerDay;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WorkspaceInfo {
        private UUID id;
        private String name;
        private UUID ownerId;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TenantTree {
        private UUID id;
        private String name;
        private String tenantCode;
        private String tier;
        private List<TenantTree> children;
    }
}
