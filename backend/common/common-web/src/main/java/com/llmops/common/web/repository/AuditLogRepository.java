package com.llmops.common.web.repository;

import com.llmops.common.web.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 审计日志 Repository
 */
@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, UUID>, JpaSpecificationExecutor<AuditLog> {

    /**
     * 根据工作空间ID查询
     */
    Page<AuditLog> findByWorkspaceId(UUID workspaceId, Pageable pageable);

    /**
     * 根据用户ID查询
     */
    Page<AuditLog> findByUserId(String userId, Pageable pageable);

    /**
     * 根据操作类型查询
     */
    Page<AuditLog> findByAction(String action, Pageable pageable);

    /**
     * 根据资源类型和ID查询
     */
    Page<AuditLog> findByResourceTypeAndResourceId(String resourceType, UUID resourceId, Pageable pageable);

    /**
     * 统计某时间段内的操作次数
     */
    @Query("SELECT COUNT(a) FROM AuditLog a WHERE " +
           "a.workspaceId = :workspaceId AND " +
           "a.createdAt BETWEEN :startTime AND :endTime")
    Long countByWorkspaceIdAndTimeRange(
            @Param("workspaceId") UUID workspaceId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    /**
     * 按操作类型统计
     */
    @Query("SELECT a.action, COUNT(a) FROM AuditLog a WHERE " +
           "a.workspaceId = :workspaceId AND " +
           "a.createdAt BETWEEN :startTime AND :endTime " +
           "GROUP BY a.action")
    List<Object[]> countByAction(
            @Param("workspaceId") UUID workspaceId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    /**
     * 删除指定时间之前的日志
     */
    void deleteByCreatedAtBefore(LocalDateTime createdAt);
}
