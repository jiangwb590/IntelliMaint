package com.llmops.knowledge.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 退化事件实体
 * 记录轨迹上的关键事件标注
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "degradation_event", indexes = {
        @Index(name = "idx_event_equipment_time", columnList = "equipment_id, event_time"),
        @Index(name = "idx_event_type", columnList = "equipment_id, event_type")
})
public class DegradationEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "equipment_id", nullable = false)
    private UUID equipmentId;

    /**
     * 事件类型: ALERT / MAINTENANCE / FAULT / PHASE_CHANGE / THRESHOLD_BREACH
     */
    @Column(name = "event_type", nullable = false, length = 30)
    private String eventType;

    @Column(name = "event_time", nullable = false)
    private LocalDateTime eventTime;

    /**
     * 关联源ID（如告警ID、维护记录ID等）
     */
    @Column(name = "event_source_id")
    private UUID eventSourceId;

    @Column(name = "title", length = 200)
    private String title;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    /**
     * 严重程度: info / warning / critical
     */
    @Column(name = "severity", length = 20)
    private String severity;

    @Column(name = "health_score_at_event")
    private Integer healthScoreAtEvent;

    /**
     * 扩展元数据JSON
     */
    @Column(name = "metadata", columnDefinition = "text")
    private String metadata;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    /**
     * 事件类型枚举
     */
    public enum EventType {
        ALERT,
        MAINTENANCE,
        FAULT,
        PHASE_CHANGE,
        THRESHOLD_BREACH
    }
}
