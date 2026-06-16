package com.llmops.knowledge.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 告警聚合组实体
 * 同设备同时间窗口的告警自动归入一组
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "alert_group")
public class AlertGroup {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    /**
     * 去重键: equipmentId:timeWindowStart
     */
    @Column(name = "group_key", nullable = false, length = 200)
    private String groupKey;

    @Column(name = "equipment_id", nullable = false)
    private UUID equipmentId;

    @Builder.Default
    @Column(name = "alert_count")
    private Integer alertCount = 0;

    /**
     * 最高级别: info, warning, critical, emergency
     */
    @Column(name = "highest_level", length = 20)
    private String highestLevel;

    /**
     * 告警类型集合 (JSON array)
     */
    @Column(name = "alert_types", columnDefinition = "text")
    private String alertTypes;

    @Column(name = "time_window_start")
    private LocalDateTime timeWindowStart;

    @Column(name = "time_window_end")
    private LocalDateTime timeWindowEnd;

    /**
     * 自动摘要
     */
    @Column(name = "summary", length = 500)
    private String summary;

    @Builder.Default
    @Column(name = "resolved")
    private Boolean resolved = false;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (alertCount == null) {
            alertCount = 0;
        }
        if (resolved == null) {
            resolved = false;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
