package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.PredictionResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PredictionResultRepository extends JpaRepository<PredictionResult, UUID> {

    /**
     * 查询设备最新预测结果
     */
    Optional<PredictionResult> findFirstByEquipmentIdOrderByCreatedAtDesc(UUID equipmentId);

    /**
     * 查询设备指定类型的最新预测
     */
    Optional<PredictionResult> findFirstByEquipmentIdAndPredictionTypeOrderByCreatedAtDesc(
            UUID equipmentId, String predictionType);

    /**
     * 查询工作空间下高风险设备
     */
    @Query("SELECT p FROM PredictionResult p WHERE p.workspaceId = :workspaceId " +
            "AND p.riskLevel IN ('high', 'critical') " +
            "AND p.createdAt >= :since " +
            "ORDER BY p.faultProbability DESC")
    List<PredictionResult> findHighRiskEquipment(@Param("workspaceId") UUID workspaceId,
                                                  @Param("since") LocalDateTime since);

    /**
     * 查询设备预测历史
     */
    List<PredictionResult> findByEquipmentIdAndCreatedAtAfterOrderByCreatedAtDesc(
            UUID equipmentId, LocalDateTime since);

    /**
     * 统计各风险级别数量
     */
    @Query("SELECT p.riskLevel, COUNT(p) FROM PredictionResult p " +
            "WHERE p.workspaceId = :workspaceId AND p.createdAt >= :since " +
            "GROUP BY p.riskLevel")
    List<Object[]> countByRiskLevel(@Param("workspaceId") UUID workspaceId, @Param("since") LocalDateTime since);

    /**
     * 查询指定风险级别的预测结果
     */
    List<PredictionResult> findByRiskLevelInAndCreatedAtAfter(List<String> riskLevels, LocalDateTime since);

    /**
     * 查询指定时间之后的预测结果
     */
    List<PredictionResult> findByCreatedAtAfter(LocalDateTime since);

    /**
     * 查询工作空间指定时间之后的预测结果
     */
    List<PredictionResult> findByWorkspaceIdAndCreatedAtAfter(UUID workspaceId, LocalDateTime since);
}
