package com.llmops.knowledge.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 预警规则实体
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "alert_rule")
public class AlertRule {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "description", length = 500)
    private String description;

    /**
     * 规则类型: THRESHOLD, PREDICTION, COMPOSITE
     */
    @Column(name = "rule_type", nullable = false, length = 50)
    private String ruleType;

    /**
     * 设备ID，空表示应用于所有设备
     */
    @Column(name = "equipment_id")
    private UUID equipmentId;

    /**
     * 监控的传感器类型
     */
    @Column(name = "sensor_types")
    private String[] sensorTypes;

    /**
     * 条件配置 (JSON)
     */
    @Column(name = "condition_config", nullable = false, columnDefinition = "jsonb")
    private String conditionConfig;

    /**
     * 预警级别: info, warning, critical, emergency
     */
    @Column(name = "alert_level", nullable = false, length = 20)
    private String alertLevel;

    /**
     * 通知渠道
     */
    @Column(name = "notification_channels")
    private String[] notificationChannels;

    /**
     * 接收人
     */
    @Column(name = "recipients")
    private String[] recipients;

    /**
     * 冷却时间（分钟）
     */
    @Column(name = "cooldown_minutes")
    private Integer cooldownMinutes;

    @Column(name = "enabled")
    private Boolean enabled;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (enabled == null) {
            enabled = true;
        }
        if (cooldownMinutes == null) {
            cooldownMinutes = 60;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
