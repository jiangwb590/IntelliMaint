package com.llmops.workflow.repository;

import com.llmops.workflow.entity.Workflow;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 工作流 Repository
 */
@Repository
public interface WorkflowRepository extends JpaRepository<Workflow, UUID> {

    /**
     * 根据工作空间ID查询工作流列表（分页）
     */
    @Query("SELECT w FROM Workflow w WHERE (:workspaceId IS NULL OR w.workspaceId = :workspaceId) ORDER BY w.updatedAt DESC")
    Page<Workflow> findByWorkspaceId(@Param("workspaceId") UUID workspaceId, Pageable pageable);

    /**
     * 根据工作空间ID和状态查询工作流列表
     */
    @Query("SELECT w FROM Workflow w WHERE (:workspaceId IS NULL OR w.workspaceId = :workspaceId) AND w.status = :status ORDER BY w.updatedAt DESC")
    Page<Workflow> findByWorkspaceIdAndStatus(@Param("workspaceId") UUID workspaceId, @Param("status") String status, Pageable pageable);

    /**
     * 搜索工作流（根据名称或描述）
     */
    @Query("SELECT w FROM Workflow w WHERE (:workspaceId IS NULL OR w.workspaceId = :workspaceId) AND " +
           "(LOWER(w.name) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(w.description) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "ORDER BY w.updatedAt DESC")
    Page<Workflow> searchByWorkspaceIdAndKeyword(@Param("workspaceId") UUID workspaceId,
                                                  @Param("keyword") String keyword,
                                                  Pageable pageable);

    /**
     * 根据英文名称查询工作流
     */
    Optional<Workflow> findByNameEnAndWorkspaceId(String nameEn, UUID workspaceId);

    /**
     * 检查英文名称是否已存在
     */
    boolean existsByNameEnAndWorkspaceId(String nameEn, UUID workspaceId);

    /**
     * 根据工作空间ID统计工作流数量
     */
    long countByWorkspaceId(UUID workspaceId);

    /**
     * 根据工作空间ID和状态统计工作流数量
     */
    long countByWorkspaceIdAndStatus(UUID workspaceId, String status);
}