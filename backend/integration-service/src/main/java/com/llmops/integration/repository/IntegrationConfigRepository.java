package com.llmops.integration.repository;

import com.llmops.integration.entity.IntegrationConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * 集成配置 Repository
 */
@Repository
public interface IntegrationConfigRepository extends JpaRepository<IntegrationConfig, UUID> {

    /**
     * 按工作空间查询
     */
    List<IntegrationConfig> findByWorkspaceId(UUID workspaceId);

    /**
     * 按状态查询
     */
    List<IntegrationConfig> findByStatus(IntegrationConfig.ConnectorStatus status);

    /**
     * 按工作空间和类型查询
     */
    List<IntegrationConfig> findByWorkspaceIdAndConnectorType(
            UUID workspaceId, 
            IntegrationConfig.ConnectorType connectorType);

    /**
     * 按工作空间和状态查询
     */
    List<IntegrationConfig> findByWorkspaceIdAndStatus(
            UUID workspaceId,
            IntegrationConfig.ConnectorStatus status);

    /**
     * 按启用状态查询
     */
    List<IntegrationConfig> findByEnabledTrue();
}
