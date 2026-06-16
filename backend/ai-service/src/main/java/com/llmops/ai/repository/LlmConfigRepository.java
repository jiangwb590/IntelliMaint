package com.llmops.ai.repository;

import com.llmops.ai.entity.LlmConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * LLM 配置 Repository
 */
@Repository
public interface LlmConfigRepository extends JpaRepository<LlmConfig, UUID> {

    /**
     * 查找工作空间的所有 LLM 配置
     */
    List<LlmConfig> findByWorkspaceIdOrderByIsDefaultDescCreatedAtDesc(UUID workspaceId);

    /**
     * 查找工作空间的启用的 LLM 配置
     */
    List<LlmConfig> findByWorkspaceIdAndEnabledTrueOrderByIsDefaultDesc(UUID workspaceId);

    /**
     * 查找工作空间的默认 LLM 配置
     */
    Optional<LlmConfig> findByWorkspaceIdAndIsDefaultTrue(UUID workspaceId);

    /**
     * 查找工作空间指定提供商的配置
     */
    Optional<LlmConfig> findByWorkspaceIdAndProvider(UUID workspaceId, String provider);

    /**
     * 查找工作空间指定提供商的启用配置
     */
    Optional<LlmConfig> findByWorkspaceIdAndProviderAndEnabledTrue(UUID workspaceId, String provider);

    /**
     * 统计工作空间的配置数量
     */
    long countByWorkspaceId(UUID workspaceId);

    /**
     * 清除工作空间的默认标记
     */
    @Query("UPDATE LlmConfig c SET c.isDefault = false WHERE c.workspaceId = :workspaceId")
    void clearDefaultFlag(@Param("workspaceId") UUID workspaceId);

    /**
     * 检查配置名称是否已存在
     */
    boolean existsByWorkspaceIdAndName(UUID workspaceId, String name);
}
