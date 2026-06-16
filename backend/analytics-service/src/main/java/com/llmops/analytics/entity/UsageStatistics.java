package com.llmops.analytics.entity;

import com.llmops.common.web.base.BaseEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.util.UUID;

/**
 * 使用量统计实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "usage_statistics", indexes = {
    @Index(name = "idx_app_date", columnList = "app_id, stat_date"),
    @Index(name = "idx_user_date", columnList = "user_id, stat_date"),
    @Index(name = "idx_workspace_date", columnList = "workspace_id, stat_date")
})
public class UsageStatistics extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "app_id")
    private UUID appId;

    @Column(name = "user_id")
    private String userId;

    @Column(name = "stat_date", nullable = false)
    private LocalDate statDate;

    @Column(name = "api_calls")
    private Long apiCalls = 0L;

    @Column(name = "token_input")
    private Long tokenInput = 0L;

    @Column(name = "token_output")
    private Long tokenOutput = 0L;

    @Column(name = "token_total")
    private Long tokenTotal = 0L;

    @Column(name = "conversation_count")
    private Long conversationCount = 0L;

    @Column(name = "message_count")
    private Long messageCount = 0L;

    @Column(name = "avg_latency_ms")
    private Long avgLatencyMs = 0L;

    @Column(name = "error_count")
    private Long errorCount = 0L;
}
