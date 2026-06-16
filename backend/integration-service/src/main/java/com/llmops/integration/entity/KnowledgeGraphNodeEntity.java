package com.llmops.integration.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 知识图谱实体节点
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "knowledge_graph_node")
public class KnowledgeGraphNodeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    /** 实体名称 */
    @Column(length = 200, nullable = false)
    private String name;

    /** 实体类型: EQUIPMENT / FAULT / SOLUTION / PART / PERSON / KNOWLEDGE / SYMPTOM / CAUSE */
    @Column(name = "entity_type", length = 30, nullable = false)
    private String entityType;

    /** 描述 */
    @Column(columnDefinition = "TEXT")
    private String description;

    /** 外部引用ID（关联设备、故障案例等的ID） */
    @Column(name = "reference_id")
    private UUID referenceId;

    /** 属性JSON */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "properties", columnDefinition = "jsonb")
    private String properties;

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
