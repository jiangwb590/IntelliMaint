package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.ProcessDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ProcessDocumentRepository extends JpaRepository<ProcessDocument, UUID> {
    List<ProcessDocument> findByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);
    Optional<ProcessDocument> findByIdAndWorkspaceId(UUID id, UUID workspaceId);
}
