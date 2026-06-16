package com.llmops.analytics.repository;

import com.llmops.analytics.entity.DailyActiveUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DailyActiveUserRepository extends JpaRepository<DailyActiveUser, UUID> {

    Optional<DailyActiveUser> findByWorkspaceIdAndAppIdAndStatDate(
            UUID workspaceId, UUID appId, LocalDate statDate);

    List<DailyActiveUser> findByWorkspaceIdAndStatDateBetweenOrderByStatDateAsc(
            UUID workspaceId, LocalDate startDate, LocalDate endDate);

    List<DailyActiveUser> findByAppIdAndStatDateBetweenOrderByStatDateAsc(
            UUID appId, LocalDate startDate, LocalDate endDate);

    // 新的查询方法
    List<DailyActiveUser> findByWorkspaceIdAndAppIdAndStatDateBetween(
            UUID workspaceId, UUID appId, LocalDate startDate, LocalDate endDate);

    List<DailyActiveUser> findByWorkspaceIdAndStatDateBetween(
            UUID workspaceId, LocalDate startDate, LocalDate endDate);

    @Query("SELECT SUM(d.totalConversations) FROM DailyActiveUser d WHERE d.workspaceId = :workspaceId AND d.appId = :appId AND d.statDate BETWEEN :startDate AND :endDate")
    Long sumConversationsByWorkspaceAndAppAndDateRange(@Param("workspaceId") UUID workspaceId,
                                                        @Param("appId") UUID appId,
                                                        @Param("startDate") LocalDate startDate,
                                                        @Param("endDate") LocalDate endDate);
}
