package com.llmops.knowledge.entity;

import com.llmops.common.web.base.BaseEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Map;
import java.util.UUID;

/**
 * 知识库实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "knowledge_bases")
public class KnowledgeBase extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "name_en", length = 200)
    private String nameEn;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "icon_url", length = 500)
    private String iconUrl;

    @Column(name = "embedding_model", length = 100)
    private String embeddingModel = "text-embedding-v2";

    @Column(name = "document_count")
    private Integer documentCount = 0;

    @Column(name = "chunk_count")
    private Integer chunkCount = 0;

    @Column(length = 20)
    private String status = "active";

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "settings")
    private Map<String, Object> settings;
}
