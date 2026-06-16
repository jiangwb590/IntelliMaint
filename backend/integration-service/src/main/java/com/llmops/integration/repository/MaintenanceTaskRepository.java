package com.llmops.integration.repository;

import com.llmops.integration.entity.MaintenanceTaskEntity;
import com.llmops.integration.entity.MaintenanceTaskEntity.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MaintenanceTaskRepository extends JpaRepository<MaintenanceTaskEntity, UUID> {

    List<MaintenanceTaskEntity> findByStatus(TaskStatus status);

    List<MaintenanceTaskEntity> findByStatusIn(List<TaskStatus> statuses);

    Optional<MaintenanceTaskEntity> findByCode(String code);

    List<MaintenanceTaskEntity> findByWorkspaceId(UUID workspaceId);

    List<MaintenanceTaskEntity> findByWorkspaceIdAndStatusIn(UUID workspaceId, List<TaskStatus> statuses);

    long countByStatus(TaskStatus status);
}
