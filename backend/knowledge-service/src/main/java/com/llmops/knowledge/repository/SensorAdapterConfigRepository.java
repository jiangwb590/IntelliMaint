package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.SensorAdapterConfigEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SensorAdapterConfigRepository extends JpaRepository<SensorAdapterConfigEntity, UUID> {

    /**
     * 按工作空间查询配置
     */
    List<SensorAdapterConfigEntity> findByWorkspaceId(UUID workspaceId);

    /**
     * 按工作空间和类型查询
     */
    List<SensorAdapterConfigEntity> findByWorkspaceIdAndAdapterType(UUID workspaceId, String adapterType);

    /**
     * 查询已启用的配置
     */
    List<SensorAdapterConfigEntity> findByEnabledTrue();

    /**
     * 按工作空间查询已启用的配置
     */
    List<SensorAdapterConfigEntity> findByWorkspaceIdAndEnabledTrue(UUID workspaceId);
}
