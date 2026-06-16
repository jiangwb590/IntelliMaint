package com.llmops.knowledge.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "auto_case_rules")
@Data
@EntityListeners(AuditingEntityListener.class)
public class AutoCaseRule {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "rule_name", nullable = false, length = 100)
    private String ruleName;

    @Column(name = "enabled", nullable = false)
    private Boolean enabled = true;

    @Column(name = "alarm_type", length = 50)
    private String alarmType;

    @Column(name = "severity", length = 20)
    private String severity;

    @Column(name = "keywords", length = 500)
    private String keywords;

    @Column(name = "priority", length = 20)
    private String priority;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "weight")
    private Integer weight = 100;

    @Column(name = "trigger_count")
    private Long triggerCount = 0L;

    @Column(name = "success_count")
    private Long successCount = 0L;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
