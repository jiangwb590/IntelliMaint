package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.ProcessParameter;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ProcessParameterRepository extends JpaRepository<ProcessParameter, UUID> {
    List<ProcessParameter> findByWorkspaceIdAndProcessDocumentIdOrderByCreatedAtDesc(UUID workspaceId, UUID processDocumentId);
    void deleteByWorkspaceIdAndProcessDocumentId(UUID workspaceId, UUID processDocumentId);
}
