package com.llmops.auth.entity;

import com.llmops.common.web.base.BaseEntity;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Map;
import java.util.UUID;

/**
 * 租户实体 — 支持集团→公司→工厂层级
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "tenants")
public class Tenant extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "tenant_code", unique = true, nullable = false, length = 50)
    private String tenantCode;

    @Column(name = "parent_id")
    private UUID parentId;

    @Column(length = 30)
    private String tier; // GROUP/COMPANY/FACTORY

    @Column(length = 30)
    private String status; // ACTIVE/SUSPENDED/DECOMMISSIONED

    @Column(name = "contact_name", length = 100)
    private String contactName;

    @Column(name = "contact_email", length = 200)
    private String contactEmail;

    @Column(name = "contact_phone", length = 30)
    private String contactPhone;

    @Column(name = "industry", length = 100)
    private String industry;

    @Column(name = "address", length = 500)
    private String address;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "settings", columnDefinition = "jsonb")
    private Map<String, Object> settings;

    @Column(name = "license_key", length = 200)
    private String licenseKey;

    @Column(name = "license_expires_at")
    private java.time.LocalDateTime licenseExpiresAt;
}
