package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.FaultMode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface FaultModeRepository extends JpaRepository<FaultMode, UUID> {

    List<FaultMode> findByWorkspaceIdAndEquipmentType(UUID workspaceId, String equipmentType);

    List<FaultMode> findByWorkspaceIdOrderByRpnDesc(UUID workspaceId);

    @Query(value = "SELECT * FROM fault_modes WHERE workspace_id = :workspaceId " +
            "AND embedding IS NOT NULL " +
            "ORDER BY (embedding::vector <=> :queryEmbedding::vector) " +
            "LIMIT :limit", nativeQuery = true)
    List<FaultMode> findSimilarByEmbedding(@Param("workspaceId") UUID workspaceId,
                                           @Param("queryEmbedding") String queryEmbedding,
                                           @Param("limit") int limit);

    List<FaultMode> findByWorkspaceIdAndRpnGreaterThanEqual(UUID workspaceId, Integer minRpn);
}
