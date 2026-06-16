package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.KnowledgeBase;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * 知识库仓库
 */
@Repository
public interface KnowledgeBaseRepository extends JpaRepository<KnowledgeBase, UUID> {

    List<KnowledgeBase> findByWorkspaceId(UUID workspaceId);

    List<KnowledgeBase> findByWorkspaceIdAndStatus(UUID workspaceId, String status);

    long countByWorkspaceId(UUID workspaceId);
}
