package com.llmops.integration.repository;

import com.llmops.integration.entity.WorkshopEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface WorkshopRepository extends JpaRepository<WorkshopEntity, UUID> {

    List<WorkshopEntity> findByWorkspaceIdOrderBySortOrder(UUID workspaceId);

    Optional<WorkshopEntity> findByWorkshopCodeAndWorkspaceId(String workshopCode, UUID workspaceId);

    long countByWorkspaceId(UUID workspaceId);
}
