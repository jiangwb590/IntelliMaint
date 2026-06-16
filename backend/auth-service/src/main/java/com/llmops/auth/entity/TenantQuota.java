package com.llmops.auth.entity;

import com.llmops.common.web.base.BaseEntity;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * 租户配额实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "tenant_quotas")
public class TenantQuota extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "max_workspaces")
    private Integer maxWorkspaces;

    @Column(name = "max_users")
    private Integer maxUsers;

    @Column(name = "max_equipment")
    private Integer maxEquipment;

    @Column(name = "max_storage_mb")
    private Integer maxStorageMb;

    @Column(name = "max_api_calls_per_day")
    private Integer maxApiCallsPerDay;

    @Column(name = "current_workspaces")
    private Integer currentWorkspaces;

    @Column(name = "current_users")
    private Integer currentUsers;

    @Column(name = "current_equipment")
    private Integer currentEquipment;

    @Column(name = "current_storage_mb")
    private Integer currentStorageMb;
}
