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
 * 文档实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "documents")
public class Document extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "knowledge_base_id", nullable = false)
    private UUID knowledgeBaseId;

    @Column(name = "file_name", nullable = false, length = 500)
    private String fileName;

    @Column(name = "file_type", length = 50)
    private String fileType;

    @Column(name = "file_size")
    private Long fileSize;

    @Column(name = "file_url", length = 1000)
    private String fileUrl;

    @Column(columnDefinition = "TEXT")
    private String content;

    /**
     * 内容哈希值（用于增量更新检测）
     */
    @Column(name = "content_hash", length = 64)
    private String contentHash;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata")
    private Map<String, Object> metadata;

    @Column(length = 20)
    private String status = "processing";

    @Column(name = "processed_at")
    private java.time.LocalDateTime processedAt;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "char_count")
    private Integer charCount;

    @Column(name = "chunk_count")
    private Integer chunkCount;

    @Column(name = "workspace_id")
    private UUID workspaceId;
}
