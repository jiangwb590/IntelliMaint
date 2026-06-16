package com.llmops.workflow.repository;

import com.llmops.workflow.entity.WorkflowTemplate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * 工作流模板仓库
 */
@Repository
public interface WorkflowTemplateRepository extends JpaRepository<WorkflowTemplate, UUID> {

    /**
     * 查询公开模板
     */
    Page<WorkflowTemplate> findByIsPublicTrueAndStatus(String status, Pageable pageable);

    /**
     * 按分类查询公开模板
     */
    Page<WorkflowTemplate> findByIsPublicTrueAndCategoryAndStatus(
            String category, String status, Pageable pageable);

    /**
     * 查询用户创建的模板
     */
    Page<WorkflowTemplate> findByCreatedBy(UUID createdBy, Pageable pageable);

    /**
     * 搜索模板
     */
    @Query("SELECT t FROM WorkflowTemplate t WHERE t.isPublic = true AND t.status = 'published' " +
           "AND (LOWER(t.name) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "OR LOWER(t.description) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    Page<WorkflowTemplate> searchPublicTemplates(@Param("keyword") String keyword, Pageable pageable);

    /**
     * 获取热门模板
     */
    @Query("SELECT t FROM WorkflowTemplate t WHERE t.isPublic = true AND t.status = 'published' " +
           "ORDER BY t.useCount DESC, t.likeCount DESC")
    List<WorkflowTemplate> findTopTemplates(Pageable pageable);

    /**
     * 获取所有分类
     */
    @Query("SELECT DISTINCT t.category FROM WorkflowTemplate t WHERE t.isPublic = true AND t.status = 'published'")
    List<String> findAllCategories();

    /**
     * 增加使用次数
     */
    @Query("UPDATE WorkflowTemplate t SET t.useCount = t.useCount + 1 WHERE t.id = :id")
    void incrementUseCount(@Param("id") UUID id);

    /**
     * 增加点赞数
     */
    @Query("UPDATE WorkflowTemplate t SET t.likeCount = t.likeCount + 1 WHERE t.id = :id")
    void incrementLikeCount(@Param("id") UUID id);

    /**
     * 按故障类型和严重程度查询已启用的工作空间模板
     */
    List<WorkflowTemplate> findByWorkspaceIdAndFaultTypeAndSeverityAndEnabledTrue(
            UUID workspaceId, String faultType, String severity);

    /**
     * 按故障类型查询已启用的工作空间模板（不限严重程度）
     */
    List<WorkflowTemplate> findByWorkspaceIdAndFaultTypeAndEnabledTrue(
            UUID workspaceId, String faultType);

    /**
     * 查询工作空间下所有已启用的模板
     */
    List<WorkflowTemplate> findByWorkspaceIdAndEnabledTrue(UUID workspaceId);
}
