package com.llmops.conversation.entity;

import com.llmops.common.web.base.BaseEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Map;
import java.util.UUID;

/**
 * 对话消息实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "messages", indexes = {
    @Index(name = "idx_conversation", columnList = "conversation_id"),
    @Index(name = "idx_parent_msg", columnList = "parent_message_id")
})
public class Message extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "conversation_id", nullable = false)
    private UUID conversationId;

    @Column(name = "parent_message_id")
    private UUID parentMessageId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private MessageRole role;

    @Column(name = "content", columnDefinition = "TEXT", nullable = false)
    private String content;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "extra_info")
    private Map<String, Object> extraInfo;

    @Column(name = "model_name", length = 100)
    private String modelName;

    @Column(name = "input_tokens")
    private Integer inputTokens;

    @Column(name = "output_tokens")
    private Integer outputTokens;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20)
    private MessageStatus status = MessageStatus.COMPLETED;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "feedback")
    private Integer feedback; // 1: 点赞, -1: 点踩, null: 无

    @Column(name = "feedback_reason", columnDefinition = "TEXT")
    private String feedbackReason;

    public enum MessageRole {
        SYSTEM,    // 系统消息
        USER,      // 用户消息
        ASSISTANT, // AI助手消息
        TOOL       // 工具调用结果
    }

    public enum MessageStatus {
        PENDING,    // 等待中
        PROCESSING, // 处理中
        COMPLETED,  // 完成
        FAILED,     // 失败
        CANCELLED   // 已取消
    }
}
