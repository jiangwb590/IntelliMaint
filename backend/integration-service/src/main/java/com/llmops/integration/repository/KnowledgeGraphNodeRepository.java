package com.llmops.integration.repository;

import com.llmops.integration.entity.KnowledgeGraphNodeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface KnowledgeGraphNodeRepository extends JpaRepository<KnowledgeGraphNodeEntity, UUID> {
    List<KnowledgeGraphNodeEntity> findByWorkspaceId(UUID workspaceId);
    List<KnowledgeGraphNodeEntity> findByWorkspaceIdAndEntityType(UUID workspaceId, String entityType);
}
