package com.llmops.integration.repository;

import com.llmops.integration.entity.EdgeCommandEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface EdgeCommandRepository extends JpaRepository<EdgeCommandEntity, UUID> {

    List<EdgeCommandEntity> findByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);

    List<EdgeCommandEntity> findByDeviceIdOrderByCreatedAtDesc(UUID deviceId);

    List<EdgeCommandEntity> findByWorkspaceIdAndStatusOrderByCreatedAtDesc(UUID workspaceId, String status);

    List<EdgeCommandEntity> findByWorkspaceIdAndDeviceIdOrderByCreatedAtDesc(UUID workspaceId, UUID deviceId);
}
