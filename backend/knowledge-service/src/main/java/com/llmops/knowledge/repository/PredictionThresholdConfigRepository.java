package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.PredictionThresholdConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 预测性维护阈值配置 Repository
 */
public interface PredictionThresholdConfigRepository extends JpaRepository<PredictionThresholdConfig, UUID> {

    Optional<PredictionThresholdConfig> findByWorkspaceIdAndEquipmentType(UUID workspaceId, String equipmentType);

    List<PredictionThresholdConfig> findByWorkspaceId(UUID workspaceId);
}
