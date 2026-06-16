package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.AlertSuppressionConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AlertSuppressionConfigRepository extends JpaRepository<AlertSuppressionConfig, UUID> {

    List<AlertSuppressionConfig> findByWorkspaceIdAndEnabledTrueOrderByPriorityAsc(UUID workspaceId);

    List<AlertSuppressionConfig> findByWorkspaceIdOrderByPriorityAsc(UUID workspaceId);

    List<AlertSuppressionConfig> findByWorkspaceIdAndSuppressionType(UUID workspaceId,
            AlertSuppressionConfig.SuppressionType suppressionType);

    List<AlertSuppressionConfig> findBySuppressionTypeAndEnabledTrue(
            AlertSuppressionConfig.SuppressionType suppressionType);
}
