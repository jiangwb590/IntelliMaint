package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.ProcessKnowledgeChunk;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ProcessKnowledgeChunkRepository extends JpaRepository<ProcessKnowledgeChunk, UUID> {

    void deleteByWorkspaceIdAndProcessDocumentId(UUID workspaceId, UUID processDocumentId);

    @Query(value = "SELECT * FROM process_knowledge_chunks " +
            "WHERE workspace_id = :workspaceId " +
            "AND enabled = true " +
            "AND (:processDocumentId IS NULL OR process_document_id = :processDocumentId) " +
            "AND embedding IS NOT NULL " +
            "AND cast(embedding as vector) <=> cast(:embedding as vector) < 1.0 " +
            "ORDER BY cast(embedding as vector) <=> cast(:embedding as vector) ASC " +
            "LIMIT :limit", nativeQuery = true)
    List<ProcessKnowledgeChunk> searchVector(
            @Param("workspaceId") UUID workspaceId,
            @Param("processDocumentId") UUID processDocumentId,
            @Param("embedding") String embedding,
            @Param("limit") int limit
    );

    @Query(value = "SELECT * FROM process_knowledge_chunks " +
            "WHERE workspace_id = :workspaceId " +
            "AND enabled = true " +
            "AND (:processDocumentId IS NULL OR process_document_id = :processDocumentId) " +
            "AND (to_tsvector('simple', content) @@ plainto_tsquery('simple', :query) " +
            "OR content ILIKE '%' || :query || '%') " +
            "ORDER BY CASE WHEN content ILIKE '%' || :query || '%' THEN 1 ELSE 0 END DESC, " +
            "ts_rank_cd(to_tsvector('simple', content), plainto_tsquery('simple', :query)) DESC " +
            "LIMIT :limit", nativeQuery = true)
    List<ProcessKnowledgeChunk> searchText(
            @Param("workspaceId") UUID workspaceId,
            @Param("processDocumentId") UUID processDocumentId,
            @Param("query") String query,
            @Param("limit") int limit
    );
}
