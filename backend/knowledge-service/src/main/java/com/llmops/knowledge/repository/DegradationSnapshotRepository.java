package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.DegradationSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DegradationSnapshotRepository extends JpaRepository<DegradationSnapshot, UUID> {

    List<DegradationSnapshot> findByEquipmentIdAndSnapshotTimeBetweenOrderBySnapshotTimeAsc(
            UUID equipmentId, LocalDateTime start, LocalDateTime end);

    Optional<DegradationSnapshot> findFirstByEquipmentIdOrderBySnapshotTimeDesc(UUID equipmentId);

    List<DegradationSnapshot> findByWorkspaceIdOrderBySnapshotTimeDesc(UUID workspaceId);

    List<DegradationSnapshot> findByEquipmentIdOrderBySnapshotTimeDesc(UUID equipmentId);

    /**
     * 查询设备最近的N条快照
     */
    List<DegradationSnapshot> findByEquipmentIdOrderBySnapshotTimeDesc(
            UUID equipmentId, org.springframework.data.domain.Pageable pageable);

    /**
     * 按退化阶段统计设备数
     */
    @Query("SELECT s.degradationPhase, COUNT(DISTINCT s.equipmentId) FROM DegradationSnapshot s " +
            "WHERE s.workspaceId = :workspaceId " +
            "AND s.snapshotTime = (SELECT MAX(s2.snapshotTime) FROM DegradationSnapshot s2 WHERE s2.equipmentId = s.equipmentId) " +
            "GROUP BY s.degradationPhase")
    List<Object[]> countByPhase(@Param("workspaceId") UUID workspaceId);

    /**
     * 查询指定阶段最近一次快照
     */
    Optional<DegradationSnapshot> findFirstByEquipmentIdAndDegradationPhaseOrderBySnapshotTimeDesc(
            UUID equipmentId, String degradationPhase);
}
