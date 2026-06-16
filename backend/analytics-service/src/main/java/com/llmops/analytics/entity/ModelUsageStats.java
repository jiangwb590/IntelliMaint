package com.llmops.analytics.entity;

import com.llmops.common.web.base.BaseEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.util.UUID;

/**
 * 模型使用量统计
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "model_usage_stats", indexes = {
    @Index(name = "idx_model_date", columnList = "model_name, stat_date"),
    @Index(name = "idx_workspace_date", columnList = "workspace_id, stat_date")
})
public class ModelUsageStats extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "app_id")
    private UUID appId;

    @Column(name = "model_name", nullable = false, length = 100)
    private String modelName;

    @Column(name = "stat_date", nullable = false)
    private LocalDate statDate;

    @Column(name = "call_count")
    private Long callCount = 0L;

    @Column(name = "token_input")
    private Long tokenInput = 0L;

    @Column(name = "token_output")
    private Long tokenOutput = 0L;

    @Column(name = "token_total")
    private Long tokenTotal = 0L;

    @Column(name = "avg_latency_ms")
    private Long avgLatencyMs = 0L;

    @Column(name = "cost_estimate")
    private Double costEstimate = 0.0;
}
