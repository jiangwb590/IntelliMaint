package com.llmops.integration.repository;

import com.llmops.integration.entity.ComplianceClauseEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ComplianceClauseRepository extends JpaRepository<ComplianceClauseEntity, UUID> {

    List<ComplianceClauseEntity> findByWorkspaceIdOrderBySortOrderAsc(UUID workspaceId);

    List<ComplianceClauseEntity> findByWorkspaceIdAndCategoryOrderBySortOrderAsc(UUID workspaceId, String category);

    long countByWorkspaceId(UUID workspaceId);
}
