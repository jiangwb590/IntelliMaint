package com.llmops.workflow.repository;

import com.llmops.workflow.entity.WorkflowVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 工作流版本仓库
 */
@Repository
public interface WorkflowVersionRepository extends JpaRepository<WorkflowVersion, UUID> {

    /**
     * 查找工作流的所有版本
     */
    List<WorkflowVersion> findByWorkflowIdOrderByVersionNumberDesc(UUID workflowId);

    /**
     * 查找工作流的当前版本
     */
    Optional<WorkflowVersion> findByWorkflowIdAndIsCurrentTrue(UUID workflowId);

    /**
     * 查找工作流的指定版本
     */
    Optional<WorkflowVersion> findByWorkflowIdAndVersionNumber(UUID workflowId, Integer versionNumber);

    /**
     * 获取工作流的最大版本号
     */
    @Query("SELECT MAX(wv.versionNumber) FROM WorkflowVersion wv WHERE wv.workflowId = :workflowId")
    Integer getMaxVersionNumber(@Param("workflowId") UUID workflowId);

    /**
     * 查找所有当前版本
     */
    @Query("SELECT wv FROM WorkflowVersion wv WHERE wv.isCurrent = true AND wv.status = 'published'")
    List<WorkflowVersion> findAllCurrentVersions();

    /**
     * 将工作流的所有版本设置为非当前版本
     */
    @Modifying
    @Query("UPDATE WorkflowVersion wv SET wv.isCurrent = false WHERE wv.workflowId = :workflowId")
    int clearCurrentVersion(@Param("workflowId") UUID workflowId);
}