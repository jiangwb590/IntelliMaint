package com.llmops.auth.repository;

import com.llmops.auth.entity.Workspace;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * 工作空间仓库
 */
@Repository
public interface WorkspaceRepository extends JpaRepository<Workspace, UUID> {

    List<Workspace> findByOwnerId(UUID ownerId);

    List<Workspace> findByTenantId(UUID tenantId);
}
