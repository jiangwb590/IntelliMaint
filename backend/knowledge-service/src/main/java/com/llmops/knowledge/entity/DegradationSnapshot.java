package com.llmops.knowledge.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 退化快照实体
 * 记录设备在某个时间点的退化状态
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "degradation_snapshot", indexes = {
        @Index(name = "idx_degradation_equipment_time", columnList = "equipment_id, snapshot_time"),
        @Index(name = "idx_degradation_workspace", columnList = "workspace_id"),
        @Index(name = "idx_degradation_phase", columnList = "equipment_id, degradation_phase")
})
public class DegradationSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "equipment_id", nullable = false)
    private UUID equipmentId;

    @Column(name = "snapshot_time", nullable = false)
    private LocalDateTime snapshotTime;

    @Column(name = "health_score")
    private Integer healthScore;

    @Column(name = "fault_probability", precision = 5, scale = 2)
    private BigDecimal faultProbability;

    @Column(name = "anomaly_score", precision = 5, scale = 2)
    private BigDecimal anomalyScore;

    /**
     * 退化阶段: NORMAL / MILD_DEGRADATION / MODERATE_DEGRADATION / SEVERE_DEGRADATION / FAULT
     */
    @Column(name = "degradation_phase", nullable = false, length = 30)
    private String degradationPhase;

    /**
     * 退化速率(分数/天)，负数表示退化中
     */
    @Column(name = "degradation_rate", precision = 8, scale = 4)
    private BigDecimal degradationRate;

    @Column(name = "remaining_useful_life_hours")
    private Integer remainingUsefulLifeHours;

    @Column(name = "rul_confidence_lower")
    private Integer rulConfidenceLower;

    @Column(name = "rul_confidence_upper")
    private Integer rulConfidenceUpper;

    /**
     * 五维评分JSON
     */
    @Column(name = "dimension_scores", columnDefinition = "text")
    private String dimensionScores;

    /**
     * 贡献退化的主导传感器类型
     */
    @Column(name = "dominant_sensor_type", length = 50)
    private String dominantSensorType;

    /**
     * 主导传感器趋势方向: rising / falling / stable
     */
    @Column(name = "dominant_sensor_trend", length = 20)
    private String dominantSensorTrend;

    /**
     * 事件标注JSON
     */
    @Column(name = "event_annotations", columnDefinition = "text")
    private String eventAnnotations;

    @Column(name = "model_version", length = 50)
    private String modelVersion;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (snapshotTime == null) {
            snapshotTime = LocalDateTime.now();
        }
    }

    /**
     * 退化阶段枚举
     */
    public enum Phase {
        NORMAL("正常", 85, 100),
        MILD_DEGRADATION("轻微退化", 68, 84),
        MODERATE_DEGRADATION("中度退化", 48, 67),
        SEVERE_DEGRADATION("严重退化", 25, 47),
        FAULT("故障", 0, 24);

        private final String label;
        private final int minScore;
        private final int maxScore;

        Phase(String label, int minScore, int maxScore) {
            this.label = label;
            this.minScore = minScore;
            this.maxScore = maxScore;
        }

        public String getLabel() { return label; }
        public int getMinScore() { return minScore; }
        public int getMaxScore() { return maxScore; }
    }
}
