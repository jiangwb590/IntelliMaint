package com.llmops.knowledge.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 告警抑制策略配置实体
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "alert_suppression_config")
public class AlertSuppressionConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    /**
     * 抑制类型: COOLDOWN / DEDUP / ESCALATION
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "suppression_type", nullable = false, length = 20)
    private SuppressionType suppressionType;

    /**
     * 灵活配置 (JSON)
     * COOLDOWN: {"defaultCooldownMinutes":60, "levelOverrides":{"emergency":15,"critical":30}}
     * DEDUP: {"windowMinutes":30, "groupBy":["equipmentId","alertType"], "maxPerGroup":3}
     * ESCALATION: {"rules":[{"afterMinutes":30,"fromLevel":"warning","toLevel":"critical"}]}
     */
    @Column(name = "config_json", columnDefinition = "jsonb")
    private String configJson;

    @Builder.Default
    @Column(name = "enabled")
    private Boolean enabled = true;

    @Column(name = "priority")
    @Builder.Default
    private Integer priority = 100;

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
        if (priority == null) {
            priority = 100;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public enum SuppressionType {
        COOLDOWN,
        DEDUP,
        ESCALATION
    }
}
