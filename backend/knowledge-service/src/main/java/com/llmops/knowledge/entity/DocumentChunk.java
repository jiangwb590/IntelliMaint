package com.llmops.knowledge.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 文档片段实体（向量化存储）
 */
@Data
@Entity
@Table(name = "document_chunks", indexes = {
    @Index(name = "idx_document_id", columnList = "document_id"),
    @Index(name = "idx_content_hash", columnList = "content_hash")
})
public class DocumentChunk {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "document_id", nullable = false)
    private UUID documentId;

    @Column(name = "knowledge_base_id", nullable = false)
    private UUID knowledgeBaseId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    /**
     * 内容哈希值（用于增量更新检测）
     */
    @Column(name = "content_hash", length = 64)
    private String contentHash;

    /**
     * 字符数
     */
    @Column(name = "char_count")
    private Integer charCount;

    /**
     * Token数
     */
    @Column(name = "token_count")
    private Integer tokenCount;

    /**
     * 关键词列表
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "keywords")
    private List<String> keywords;

    /**
     * 向量表示 (存储为文本格式 [x,x,x,...])
     * 使用 text 类型存储，查询时通过 SQL 转换为 vector
     */
    @Column(name = "embedding", columnDefinition = "text")
    private String embedding;

    @Column(name = "chunk_index")
    private Integer chunkIndex;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata")
    private Map<String, Object> metadata;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at")
    private LocalDateTime updatedAt = LocalDateTime.now();

    /**
     * 是否启用（用于控制该分片是否参与检索）
     */
    @Column(name = "enabled")
    private Boolean enabled = true;

    @Column(name = "workspace_id")
    private UUID workspaceId;
}
