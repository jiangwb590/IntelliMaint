package com.llmops.integration.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 5-Why分析节点实体
 * 链式结构，每个节点指向下一个why层
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "five_why_node")
public class FiveWhyNodeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "rca_id", nullable = false)
    private UUID rcaId;

    /** Why层级: 1~5 */
    @Column(name = "why_level", nullable = false)
    private Integer whyLevel;

    /** 问题/原因描述 */
    @Column(name = "question", columnDefinition = "TEXT", nullable = false)
    private String question;

    /** 回答/原因 */
    @Column(name = "answer", columnDefinition = "TEXT")
    private String answer;

    /** 证据 */
    @Column(name = "evidence", columnDefinition = "TEXT")
    private String evidence;

    /** 是否到达根因 */
    @Column(name = "is_root_cause")
    private Boolean isRootCause;

    /** 纠正措施 */
    @Column(name = "corrective_action", columnDefinition = "TEXT")
    private String correctiveAction;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
