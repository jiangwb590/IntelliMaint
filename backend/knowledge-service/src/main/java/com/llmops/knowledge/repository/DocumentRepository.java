package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.Document;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * 文档仓库
 */
@Repository
public interface DocumentRepository extends JpaRepository<Document, UUID> {

    List<Document> findByKnowledgeBaseId(UUID knowledgeBaseId);

    List<Document> findByKnowledgeBaseIdAndStatus(UUID knowledgeBaseId, String status);

    long countByKnowledgeBaseId(UUID knowledgeBaseId);

    long countByKnowledgeBaseIdAndStatus(UUID knowledgeBaseId, String status);
}
