package com.llmops.integration.repository;

import com.llmops.integration.entity.InspectionRouteEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface InspectionRouteRepository extends JpaRepository<InspectionRouteEntity, UUID> {

    List<InspectionRouteEntity> findByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);

    List<InspectionRouteEntity> findByWorkspaceIdAndStatusOrderByCreatedAtDesc(UUID workspaceId, String status);
}
