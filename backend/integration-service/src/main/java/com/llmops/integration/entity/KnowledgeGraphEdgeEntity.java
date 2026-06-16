package com.llmops.integration.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 知识图谱关系边
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "knowledge_graph_edge")
public class KnowledgeGraphEdgeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    /** 源节点ID */
    @Column(name = "source_id", nullable = false)
    private UUID sourceId;

    /** 目标节点ID */
    @Column(name = "target_id", nullable = false)
    private UUID targetId;

    /** 关系类型: CAUSES / SOLVES / RELATED_TO / HAS_PART / REQUIRES / DETECTED_BY / LOCATED_IN / SIMILAR_TO */
    @Column(name = "relation_type", length = 30, nullable = false)
    private String relationType;

    /** 关系标签（显示用） */
    @Column(length = 100)
    private String label;

    /** 权重（0-1） */
    private Double weight;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
