package com.llmops.integration.repository;

import com.llmops.integration.entity.MaintenanceScheduleEntity;
import com.llmops.integration.entity.MaintenanceScheduleEntity.ScheduleStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MaintenanceScheduleRepository extends JpaRepository<MaintenanceScheduleEntity, UUID> {

    Optional<MaintenanceScheduleEntity> findFirstByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);

    List<MaintenanceScheduleEntity> findByStatus(ScheduleStatus status);

    List<MaintenanceScheduleEntity> findByWorkspaceId(UUID workspaceId);

    Optional<MaintenanceScheduleEntity> findFirstByOrderByCreatedAtDesc();
}
