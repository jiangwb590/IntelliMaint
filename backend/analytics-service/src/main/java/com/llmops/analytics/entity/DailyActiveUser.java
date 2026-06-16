package com.llmops.analytics.entity;

import com.llmops.common.web.base.BaseEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.util.UUID;

/**
 * 日活跃用户统计
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "daily_active_users", indexes = {
    @Index(name = "idx_workspace_date", columnList = "workspace_id, stat_date"),
    @Index(name = "idx_app_date", columnList = "app_id, stat_date")
})
public class DailyActiveUser extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "app_id")
    private UUID appId;

    @Column(name = "stat_date", nullable = false)
    private LocalDate statDate;

    @Column(name = "dau")
    private Integer dau = 0;

    @Column(name = "mau")
    private Integer mau = 0;

    @Column(name = "new_users")
    private Integer newUsers = 0;

    @Column(name = "returning_users")
    private Integer returningUsers = 0;

    @Column(name = "total_conversations")
    private Integer totalConversations = 0;

    @Column(name = "total_messages")
    private Integer totalMessages = 0;
}
