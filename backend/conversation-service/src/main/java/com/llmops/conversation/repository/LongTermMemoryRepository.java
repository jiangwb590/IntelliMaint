package com.llmops.conversation.repository;

import com.llmops.conversation.entity.LongTermMemory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 长期记忆仓库
 */
@Repository
public interface LongTermMemoryRepository extends JpaRepository<LongTermMemory, UUID> {

    /**
     * 查找应用的所有活跃记忆
     */
    List<LongTermMemory> findByAppIdAndIsActiveTrueOrderByImportanceScoreDesc(UUID appId);

    /**
     * 查找应用的指定类型的记忆
     */
    List<LongTermMemory> findByAppIdAndMemoryTypeAndIsActiveTrueOrderByImportanceScoreDesc(
            UUID appId, String memoryType);

    /**
     * 查找应用的会话相关记忆
     */
    List<LongTermMemory> findByAppIdAndConversationIdAndIsActiveTrueOrderByCreatedAtDesc(
            UUID appId, UUID conversationId);

    /**
     * 查找高重要性记忆
     */
    @Query("SELECT m FROM LongTermMemory m WHERE m.appId = :appId AND m.isActive = true " +
           "AND m.importanceScore >= :minScore ORDER BY m.importanceScore DESC, m.lastUsedAt DESC")
    List<LongTermMemory> findHighImportanceMemories(
            @Param("appId") UUID appId, 
            @Param("minScore") Double minScore);

    /**
     * 根据关键词搜索记忆（搜索内容和关键词）
     */
    @Query(value = "SELECT * FROM long_term_memories WHERE app_id = :appId AND is_active = true " +
           "AND (LOWER(content) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "OR EXISTS (SELECT 1 FROM json_array_elements_text(keywords) k WHERE LOWER(k) LIKE LOWER(CONCAT('%', :keyword, '%'))))",
           nativeQuery = true)
    List<LongTermMemory> searchByKeyword(@Param("appId") UUID appId, @Param("keyword") String keyword);

    /**
     * 增加访问次数
     */
    @Modifying
    @Query("UPDATE LongTermMemory m SET m.accessCount = m.accessCount + 1, " +
           "m.lastUsedAt = CURRENT_TIMESTAMP WHERE m.id = :id")
    void incrementAccessCount(@Param("id") UUID id);

    /**
     * 查找过期的记忆
     */
    @Query("SELECT m FROM LongTermMemory m WHERE m.expiresAt IS NOT NULL " +
           "AND m.expiresAt < :now AND m.isActive = true")
    List<LongTermMemory> findExpiredMemories(@Param("now") LocalDateTime now);

    /**
     * 软删除过期记忆
     */
    @Modifying
    @Query("UPDATE LongTermMemory m SET m.isActive = false WHERE m.expiresAt IS NOT NULL " +
           "AND m.expiresAt < :now AND m.isActive = true")
    int softDeleteExpiredMemories(@Param("now") LocalDateTime now);

    /**
     * 统计应用的记忆数量
     */
    long countByAppIdAndIsActiveTrue(UUID appId);

    /**
     * 删除应用的所有记忆
     */
    @Modifying
    @Query("UPDATE LongTermMemory m SET m.isActive = false WHERE m.appId = :appId")
    void softDeleteByAppId(@Param("appId") UUID appId);

    /**
     * 获取最近使用的记忆（按重要性排序）
     */
    @Query(value = "SELECT * FROM long_term_memories WHERE app_id = :appId AND is_active = true " +
           "ORDER BY importance_score DESC, last_used_at DESC NULLS LAST LIMIT :limit", 
           nativeQuery = true)
    List<LongTermMemory> findTopMemories(@Param("appId") UUID appId, @Param("limit") int limit);
}
