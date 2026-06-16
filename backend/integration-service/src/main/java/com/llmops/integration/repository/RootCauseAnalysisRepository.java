package com.llmops.integration.repository;

import com.llmops.integration.entity.RootCauseAnalysisEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * 根因分析Repository
 */
@Repository
public interface RootCauseAnalysisRepository extends JpaRepository<RootCauseAnalysisEntity, UUID> {

    List<RootCauseAnalysisEntity> findByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);

    List<RootCauseAnalysisEntity> findByFaultCaseIdOrderByCreatedAtDesc(UUID faultCaseId);

    List<RootCauseAnalysisEntity> findByEquipmentIdOrderByCreatedAtDesc(UUID equipmentId);

    List<RootCauseAnalysisEntity> findByWorkspaceIdAndStatus(UUID workspaceId, String status);

    List<RootCauseAnalysisEntity> findByWorkspaceIdAndAnalysisMethod(UUID workspaceId, String analysisMethod);
}
