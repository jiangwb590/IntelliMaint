package com.llmops.conversation.repository;

import com.llmops.conversation.entity.Message;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface MessageRepository extends JpaRepository<Message, UUID> {

    /**
     * 查询会话的消息列表（按时间正序）
     */
    Page<Message> findByConversationIdOrderByCreatedAtAsc(UUID conversationId, Pageable pageable);

    /**
     * 查询会话的消息列表（按时间倒序）
     */
    Page<Message> findByConversationIdOrderByCreatedAtDesc(UUID conversationId, Pageable pageable);

    /**
     * 获取最近的N条消息作为上下文
     */
    List<Message> findTop20ByConversationIdAndRoleInOrderByCreatedAtDesc(
            UUID conversationId, List<Message.MessageRole> roles);

    /**
     * 获取会话最近的消息（用于摘要生成）
     */
    List<Message> findTop20ByConversationIdOrderByCreatedAtDesc(UUID conversationId);

    /**
     * 统计会话消息数
     */
    long countByConversationId(UUID conversationId);

    /**
     * 更新消息反馈
     */
    @Modifying
    @Query("UPDATE Message m SET m.feedback = :feedback, m.feedbackReason = :reason " +
           "WHERE m.id = :messageId")
    void updateFeedback(UUID messageId, Integer feedback, String reason);

    /**
     * 删除会话的所有消息
     */
    @Modifying
    @Query("DELETE FROM Message m WHERE m.conversationId = :conversationId")
    void deleteByConversationId(UUID conversationId);

    /**
     * 获取某条消息之后的所有消息（用于分支对话）
     */
    List<Message> findByConversationIdAndCreatedAtAfterOrderByCreatedAtAsc(
            UUID conversationId, java.time.LocalDateTime createdAt);
}
