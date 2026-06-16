package com.llmops.integration.repository;

import com.llmops.integration.entity.ComplianceAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ComplianceAuditRepository extends JpaRepository<ComplianceAuditEntity, UUID> {

    List<ComplianceAuditEntity> findByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);

    List<ComplianceAuditEntity> findByWorkspaceIdAndStatusOrderByCreatedAtDesc(UUID workspaceId, String status);
}
