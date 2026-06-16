package com.llmops.analytics.repository;

import com.llmops.analytics.entity.ModelUsageStats;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ModelUsageStatsRepository extends JpaRepository<ModelUsageStats, UUID> {

    Optional<ModelUsageStats> findByWorkspaceIdAndAppIdAndModelNameAndStatDate(
            UUID workspaceId, UUID appId, String modelName, LocalDate statDate);

    List<ModelUsageStats> findByWorkspaceIdAndStatDateBetweenOrderByStatDateDesc(
            UUID workspaceId, LocalDate startDate, LocalDate endDate);

    @Query("SELECT m.modelName, SUM(m.callCount), SUM(m.tokenTotal), AVG(m.avgLatencyMs) " +
           "FROM ModelUsageStats m WHERE m.workspaceId = :workspaceId AND m.statDate BETWEEN :startDate AND :endDate " +
           "GROUP BY m.modelName ORDER BY SUM(m.callCount) DESC")
    List<Object[]> aggregateByModel(@Param("workspaceId") UUID workspaceId,
                                    @Param("startDate") LocalDate startDate,
                                    @Param("endDate") LocalDate endDate);

    // 新的查询方法
    List<ModelUsageStats> findByWorkspaceIdAndAppIdAndStatDateBetween(
            UUID workspaceId, UUID appId, LocalDate startDate, LocalDate endDate);

    List<ModelUsageStats> findByWorkspaceIdAndStatDateBetween(
            UUID workspaceId, LocalDate startDate, LocalDate endDate);

    @Query("SELECT AVG(m.avgLatencyMs) FROM ModelUsageStats m WHERE m.workspaceId = :workspaceId AND m.appId = :appId AND m.statDate BETWEEN :startDate AND :endDate")
    Double avgLatencyByWorkspaceAndAppAndDateRange(@Param("workspaceId") UUID workspaceId,
                                                    @Param("appId") UUID appId,
                                                    @Param("startDate") LocalDate startDate,
                                                    @Param("endDate") LocalDate endDate);
}
