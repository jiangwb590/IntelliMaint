package com.llmops.integration.repository;

import com.llmops.integration.entity.EdgeDeviceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EdgeDeviceRepository extends JpaRepository<EdgeDeviceEntity, UUID> {

    List<EdgeDeviceEntity> findByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);

    List<EdgeDeviceEntity> findByWorkspaceIdAndStatusOrderByCreatedAtDesc(UUID workspaceId, String status);

    List<EdgeDeviceEntity> findByWorkspaceIdAndTypeOrderByCreatedAtDesc(UUID workspaceId, String type);

    Optional<EdgeDeviceEntity> findByDeviceCode(String deviceCode);

    long countByWorkspaceIdAndStatus(UUID workspaceId, String status);
}
