package com.llmops.integration.repository;

import com.llmops.integration.entity.KnowledgeGraphEdgeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface KnowledgeGraphEdgeRepository extends JpaRepository<KnowledgeGraphEdgeEntity, UUID> {
    List<KnowledgeGraphEdgeEntity> findByWorkspaceId(UUID workspaceId);
    List<KnowledgeGraphEdgeEntity> findBySourceId(UUID sourceId);
    List<KnowledgeGraphEdgeEntity> findByTargetId(UUID targetId);
    void deleteByWorkspaceId(UUID workspaceId);
}
