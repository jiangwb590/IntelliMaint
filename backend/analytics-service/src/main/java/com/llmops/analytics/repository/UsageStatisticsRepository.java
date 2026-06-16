package com.llmops.analytics.repository;

import com.llmops.analytics.entity.UsageStatistics;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UsageStatisticsRepository extends JpaRepository<UsageStatistics, UUID> {

    Optional<UsageStatistics> findByWorkspaceIdAndAppIdAndUserIdAndStatDate(
            UUID workspaceId, UUID appId, String userId, LocalDate statDate);

    List<UsageStatistics> findByWorkspaceIdAndStatDateBetweenOrderByStatDate(
            UUID workspaceId, LocalDate startDate, LocalDate endDate);

    List<UsageStatistics> findByAppIdAndStatDateBetweenOrderByStatDate(
            UUID appId, LocalDate startDate, LocalDate endDate);

    @Query("SELECT SUM(u.tokenTotal) FROM UsageStatistics u WHERE u.workspaceId = :workspaceId AND u.statDate BETWEEN :startDate AND :endDate")
    Long sumTokenTotalByWorkspaceAndDateRange(@Param("workspaceId") UUID workspaceId,
                                               @Param("startDate") LocalDate startDate,
                                               @Param("endDate") LocalDate endDate);

    @Query("SELECT SUM(u.apiCalls) FROM UsageStatistics u WHERE u.workspaceId = :workspaceId AND u.statDate BETWEEN :startDate AND :endDate")
    Long sumApiCallsByWorkspaceAndDateRange(@Param("workspaceId") UUID workspaceId,
                                            @Param("startDate") LocalDate startDate,
                                            @Param("endDate") LocalDate endDate);

    // 应用级别查询
    List<UsageStatistics> findByWorkspaceIdAndAppIdAndStatDateBetweenOrderByStatDate(
            UUID workspaceId, UUID appId, LocalDate startDate, LocalDate endDate);

    @Query("SELECT SUM(u.tokenTotal) FROM UsageStatistics u WHERE u.workspaceId = :workspaceId AND u.appId = :appId AND u.statDate BETWEEN :startDate AND :endDate")
    Long sumTokenTotalByWorkspaceAndAppAndDateRange(@Param("workspaceId") UUID workspaceId,
                                                     @Param("appId") UUID appId,
                                                     @Param("startDate") LocalDate startDate,
                                                     @Param("endDate") LocalDate endDate);

    @Query("SELECT SUM(u.apiCalls) FROM UsageStatistics u WHERE u.workspaceId = :workspaceId AND u.appId = :appId AND u.statDate BETWEEN :startDate AND :endDate")
    Long sumApiCallsByWorkspaceAndAppAndDateRange(@Param("workspaceId") UUID workspaceId,
                                                   @Param("appId") UUID appId,
                                                   @Param("startDate") LocalDate startDate,
                                                   @Param("endDate") LocalDate endDate);
}
