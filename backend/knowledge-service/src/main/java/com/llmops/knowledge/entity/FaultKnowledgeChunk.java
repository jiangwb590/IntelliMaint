package com.llmops.knowledge.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
@Entity
@Table(name = "fault_knowledge_chunks", indexes = {
    @Index(name = "idx_fk_workspace", columnList = "workspace_id"),
    @Index(name = "idx_fk_equipment", columnList = "equipment_id"),
    @Index(name = "idx_fk_source", columnList = "source_type,source_id")
})
public class FaultKnowledgeChunk {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "equipment_id")
    private UUID equipmentId;

    @Column(name = "source_type", nullable = false, length = 50)
    private String sourceType;

    @Column(name = "source_id", nullable = false)
    private UUID sourceId;

    @Column(length = 300)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "content_hash", length = 64)
    private String contentHash;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "keywords")
    private List<String> keywords;

    @Column(name = "embedding", columnDefinition = "text")
    private String embedding;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata")
    private Map<String, Object> metadata;

    @Column(name = "chunk_index")
    private Integer chunkIndex;

    @Column(name = "enabled")
    private Boolean enabled = true;

    @Column(name = "valid_period_months")
    private Integer validPeriodMonths = 12;

    @Column(name = "last_verified_at")
    private LocalDateTime lastVerifiedAt;

    @Column(name = "verification_status", length = 20)
    private String verificationStatus = "valid";

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at")
    private LocalDateTime updatedAt = LocalDateTime.now();
}
