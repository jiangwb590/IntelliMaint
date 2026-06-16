package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.FaultKnowledgeChunk;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface FaultKnowledgeChunkRepository extends JpaRepository<FaultKnowledgeChunk, UUID> {

    List<FaultKnowledgeChunk> findByWorkspaceIdAndSourceTypeAndSourceId(UUID workspaceId, String sourceType, UUID sourceId);

    void deleteByWorkspaceIdAndSourceTypeAndSourceId(UUID workspaceId, String sourceType, UUID sourceId);

    List<FaultKnowledgeChunk> findByWorkspaceIdAndSourceTypeIn(UUID workspaceId, List<String> sourceTypes);

    List<FaultKnowledgeChunk> findByEnabled(Boolean enabled);

    @Query(value = "SELECT * FROM fault_knowledge_chunks " +
            "WHERE workspace_id = :workspaceId " +
            "AND enabled = true " +
            "AND (:equipmentId IS NULL OR equipment_id = :equipmentId) " +
            "AND embedding IS NOT NULL " +
            "AND cast(embedding as vector) <=> cast(:embedding as vector) < 1.0 " +
            "ORDER BY cast(embedding as vector) <=> cast(:embedding as vector) ASC " +
            "LIMIT :limit", nativeQuery = true)
    List<FaultKnowledgeChunk> searchVector(
            @Param("workspaceId") UUID workspaceId,
            @Param("equipmentId") UUID equipmentId,
            @Param("embedding") String embedding,
            @Param("limit") int limit
    );

    @Query(value = "SELECT * FROM fault_knowledge_chunks " +
            "WHERE workspace_id = :workspaceId " +
            "AND enabled = true " +
            "AND (:equipmentId IS NULL OR equipment_id = :equipmentId) " +
            "AND (to_tsvector('simple', content) @@ plainto_tsquery('simple', :query) " +
            "OR content ILIKE '%' || :query || '%') " +
            "ORDER BY CASE WHEN content ILIKE '%' || :query || '%' THEN 1 ELSE 0 END DESC, " +
            "ts_rank_cd(to_tsvector('simple', content), plainto_tsquery('simple', :query)) DESC " +
            "LIMIT :limit", nativeQuery = true)
    List<FaultKnowledgeChunk> searchText(
            @Param("workspaceId") UUID workspaceId,
            @Param("equipmentId") UUID equipmentId,
            @Param("query") String query,
            @Param("limit") int limit
    );
}
