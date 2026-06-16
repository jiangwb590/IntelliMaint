package com.llmops.knowledge.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 预警记录实体
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "alert_record")
public class AlertRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "rule_id")
    private UUID ruleId;

    @Column(name = "equipment_id", nullable = false)
    private UUID equipmentId;

    /**
     * 预警级别: info, warning, critical, emergency
     */
    @Column(name = "alert_level", nullable = false, length = 20)
    private String alertLevel;

    /**
     * 预警类型: THRESHOLD, PREDICTION, ANOMALY
     */
    @Column(name = "alert_type", length = 50)
    private String alertType;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "message", columnDefinition = "text")
    private String message;

    @Column(name = "prediction_result_id")
    private UUID predictionResultId;

    /**
     * 触发时的传感器数据 (JSON)
     */
    @Column(name = "sensor_data", columnDefinition = "text")
    private String sensorData;

    /**
     * 通知状态: pending, sent, failed
     */
    @Column(name = "notification_status", length = 20)
    private String notificationStatus;

    @Column(name = "notification_sent_at")
    private LocalDateTime notificationSentAt;

    @Column(name = "notification_error", columnDefinition = "text")
    private String notificationError;

    @Column(name = "acknowledged")
    private Boolean acknowledged;

    @Column(name = "acknowledged_by", length = 100)
    private String acknowledgedBy;

    @Column(name = "acknowledged_at")
    private LocalDateTime acknowledgedAt;

    /**
     * 关联工单ID
     */
    @Column(name = "work_order_id")
    private UUID workOrderId;

    /**
     * 是否被抑制
     */
    @Builder.Default
    @Column(name = "suppressed")
    private Boolean suppressed = false;

    /**
     * 抑制原因: COOLDOWN / DEDUP
     */
    @Column(name = "suppressed_reason", length = 20)
    private String suppressedReason;

    /**
     * 引起抑制的原始告警ID
     */
    @Column(name = "suppressed_by_alert_id")
    private UUID suppressedByAlertId;

    /**
     * 关联告警组ID
     */
    @Column(name = "alert_group_id")
    private UUID alertGroupId;

    /**
     * 升级来源告警ID
     */
    @Column(name = "escalated_from_id")
    private UUID escalatedFromId;

    /**
     * 升级时间
     */
    @Column(name = "escalated_at")
    private LocalDateTime escalatedAt;

    /**
     * 关联告警共享ID（用于去重关联）
     */
    @Column(name = "correlation_id", length = 50)
    private String correlationId;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (acknowledged == null) {
            acknowledged = false;
        }
        if (notificationStatus == null) {
            notificationStatus = "pending";
        }
    }
}
