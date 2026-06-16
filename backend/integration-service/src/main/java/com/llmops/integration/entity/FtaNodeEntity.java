package com.llmops.integration.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * FTA故障树节点实体
 * 采用邻接表模式存储树形结构，支持AND/OR逻辑门
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "fta_node")
public class FtaNodeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "rca_id", nullable = false)
    private UUID rcaId;

    /** 父节点ID，顶级节点为null */
    @Column(name = "parent_id")
    private UUID parentId;

    /** 节点类型: EVENT / AND_GATE / OR_GATE */
    @Column(name = "node_type", length = 20, nullable = false)
    private String nodeType;

    /** 事件类型: TOP_EVENT / INTERMEDIATE / BASIC_EVENT / UNDEVELOPED / EXTERNAL */
    @Column(name = "event_type", length = 20)
    private String eventType;

    /** 事件描述 */
    @Column(name = "description", columnDefinition = "TEXT", nullable = false)
    private String description;

    /** 发生概率（0-1） */
    @Column(name = "probability")
    private Double probability;

    /** 是否为已确认原因 */
    @Column(name = "is_confirmed")
    private Boolean isConfirmed;

    /** 证据/依据 */
    @Column(name = "evidence", columnDefinition = "TEXT")
    private String evidence;

    /** 排序序号（同层级内的顺序） */
    @Column(name = "sort_order")
    private Integer sortOrder;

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
