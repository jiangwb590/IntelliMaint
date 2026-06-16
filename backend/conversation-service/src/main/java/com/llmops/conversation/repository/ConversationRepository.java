package com.llmops.conversation.repository;

import com.llmops.conversation.entity.Conversation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface ConversationRepository extends JpaRepository<Conversation, UUID> {

    /**
     * 根据用户和应用查询会话列表
     */
    Page<Conversation> findByUserIdAndAppIdOrderByIsPinnedDescLastMessageAtDesc(
            UUID userId, UUID appId, Pageable pageable);

    /**
     * 根据工作空间查询会话列表
     */
    Page<Conversation> findByWorkspaceIdAndUserIdOrderByLastMessageAtDesc(
            UUID workspaceId, UUID userId, Pageable pageable);

    /**
     * 更新最后消息时间
     */
    @Modifying
    @org.springframework.transaction.annotation.Transactional
    @Query("UPDATE Conversation c SET c.lastMessageAt = CURRENT_TIMESTAMP, " +
           "c.messageCount = c.messageCount + 1 WHERE c.id = :conversationId")
    void updateLastMessageTime(UUID conversationId);

    /**
     * 更新Token使用量
     */
    @Modifying
    @Query("UPDATE Conversation c SET c.tokenUsage = c.tokenUsage + :tokens " +
           "WHERE c.id = :conversationId")
    void addTokenUsage(UUID conversationId, Long tokens);

    /**
     * 统计用户的会话数量
     */
    long countByUserIdAndAppId(UUID userId, UUID appId);

    /**
     * 查询置顶会话
     */
    Page<Conversation> findByUserIdAndAppIdAndIsPinnedTrueOrderByLastMessageAtDesc(
            UUID userId, UUID appId, Pageable pageable);
}
