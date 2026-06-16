package com.llmops.integration.repository;

import com.llmops.integration.entity.EdgeDataStreamEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface EdgeDataStreamRepository extends JpaRepository<EdgeDataStreamEntity, UUID> {

    List<EdgeDataStreamEntity> findByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);

    List<EdgeDataStreamEntity> findByDeviceIdOrderByCreatedAtDesc(UUID deviceId);

    List<EdgeDataStreamEntity> findByDeviceIdAndIsEnabledTrue(UUID deviceId);

    List<EdgeDataStreamEntity> findByWorkspaceIdAndDeviceIdOrderByCreatedAtDesc(UUID workspaceId, UUID deviceId);
}
