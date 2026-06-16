package com.llmops.workflow.repository;

import com.llmops.workflow.entity.MultiAgentOrchestration;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 多智能体编排 Repository
 */
@Repository
public interface MultiAgentOrchestrationRepository extends JpaRepository<MultiAgentOrchestration, UUID> {

    /**
     * 按工作空间查询
     */
    Page<MultiAgentOrchestration> findByWorkspaceId(UUID workspaceId, Pageable pageable);

    /**
     * 按工作空间和状态查询
     */
    List<MultiAgentOrchestration> findByWorkspaceIdAndStatus(UUID workspaceId, String status);

    /**
     * 按发布令牌查询
     */
    Optional<MultiAgentOrchestration> findByPublishToken(String publishToken);

    /**
     * 按关联应用查询
     */
    Optional<MultiAgentOrchestration> findByAppId(UUID appId);

    /**
     * 按工作空间统计数量
     */
    long countByWorkspaceId(UUID workspaceId);

    /**
     * 按状态统计数量
     */
    long countByWorkspaceIdAndStatus(UUID workspaceId, String status);

    /**
     * 获取所有已发布的编排
     */
    List<MultiAgentOrchestration> findByStatus(String status);
}
