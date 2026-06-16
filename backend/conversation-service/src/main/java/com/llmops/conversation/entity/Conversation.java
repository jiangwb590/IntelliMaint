package com.llmops.conversation.entity;

import com.llmops.common.web.base.BaseEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 对话会话实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "conversations", indexes = {
    @Index(name = "idx_user_app", columnList = "user_id, app_id"),
    @Index(name = "idx_workspace", columnList = "workspace_id"),
    @Index(name = "idx_created_at", columnList = "created_at")
})
public class Conversation extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "app_id", nullable = true)
    private UUID appId;

    @Column(name = "title", length = 200)
    private String title;

    @Column(name = "model_name", length = 100)
    private String modelName;

    @Column(name = "message_count")
    private Integer messageCount = 0;

    @Column(name = "token_usage")
    private Long tokenUsage = 0L;

    @Column(name = "is_pinned")
    private Boolean isPinned = false;

    @Column(name = "last_message_at")
    private LocalDateTime lastMessageAt;

    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata;
}
