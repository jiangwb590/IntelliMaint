package com.llmops.integration.repository;

import com.llmops.integration.entity.InspectionRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface InspectionRecordRepository extends JpaRepository<InspectionRecordEntity, UUID> {

    List<InspectionRecordEntity> findByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);

    List<InspectionRecordEntity> findByInspectorIdOrderByCreatedAtDesc(UUID inspectorId);

    List<InspectionRecordEntity> findByInspectorIdAndStatusOrderByCreatedAtDesc(UUID inspectorId, String status);

    List<InspectionRecordEntity> findByRouteIdOrderByCreatedAtDesc(UUID routeId);
}
