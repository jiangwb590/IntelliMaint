package com.llmops.conversation.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 长期记忆实体
 * 存储AI对话的摘要和关键信息，用于上下文增强
 */
@Data
@Entity
@Table(name = "long_term_memories")
public class LongTermMemory {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /**
     * 关联的应用ID
     */
    @Column(name = "app_id", nullable = false)
    private UUID appId;

    /**
     * 关联的会话ID
     */
    @Column(name = "conversation_id")
    private UUID conversationId;

    /**
     * 记忆类型：summary(对话摘要), fact(关键事实), preference(用户偏好), event(重要事件)
     */
    @Column(name = "memory_type", length = 50, nullable = false)
    private String memoryType;

    /**
     * 记忆内容
     */
    @Column(columnDefinition = "TEXT", nullable = false)
    private String content;

    /**
     * 重要性评分 (0.0 - 1.0)
     */
    @Column(name = "importance_score")
    private Double importanceScore;

    /**
     * 来源消息ID列表
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "source_message_ids")
    private List<UUID> sourceMessageIds;

    /**
     * 关键词/标签
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "keywords")
    private List<String> keywords;

    /**
     * 向量嵌入（用于语义检索）
     */
    @Column(name = "embedding", columnDefinition = "TEXT")
    private String embedding;

    /**
     * 访问次数
     */
    @Column(name = "access_count")
    private Integer accessCount = 0;

    /**
     * 最后使用时间
     */
    @Column(name = "last_used_at")
    private LocalDateTime lastUsedAt;

    /**
     * 过期时间（可选，用于自动清理）
     */
    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    /**
     * 是否激活
     */
    @Column(name = "is_active")
    private Boolean isActive = true;

    /**
     * 创建时间
     */
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.importanceScore == null) {
            this.importanceScore = 0.5;
        }
        if (this.accessCount == null) {
            this.accessCount = 0;
        }
        if (this.isActive == null) {
            this.isActive = true;
        }
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
