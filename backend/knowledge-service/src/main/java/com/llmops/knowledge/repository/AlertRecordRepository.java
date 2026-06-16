package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.AlertRecord;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface AlertRecordRepository extends JpaRepository<AlertRecord, UUID> {

    /**
     * 查询工作空间预警记录
     */
    List<AlertRecord> findByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);

    /**
     * 查询设备预警记录
     */
    List<AlertRecord> findByEquipmentIdOrderByCreatedAtDesc(UUID equipmentId);

    /**
     * 查询未确认的预警
     */
    @Query("SELECT a FROM AlertRecord a WHERE a.workspaceId = :workspaceId " +
            "AND a.acknowledged = false ORDER BY a.createdAt DESC")
    List<AlertRecord> findUnacknowledged(@Param("workspaceId") UUID workspaceId);

    /**
     * 按预警级别统计
     */
    @Query("SELECT a.alertLevel, COUNT(a) FROM AlertRecord a " +
            "WHERE a.workspaceId = :workspaceId AND a.createdAt >= :since " +
            "GROUP BY a.alertLevel")
    List<Object[]> countByAlertLevel(@Param("workspaceId") UUID workspaceId, @Param("since") LocalDateTime since);

    /**
     * 查询最近N小时的预警
     */
    @Query("SELECT a FROM AlertRecord a WHERE a.workspaceId = :workspaceId " +
            "AND a.createdAt >= :since ORDER BY a.createdAt DESC")
    List<AlertRecord> findRecentAlerts(@Param("workspaceId") UUID workspaceId, @Param("since") LocalDateTime since);

    // ================== P2-7 新增查询 ==================

    /**
     * 冷却检查：查找同规则同设备最近的告警
     */
    @Query("SELECT a FROM AlertRecord a WHERE a.equipmentId = :equipmentId " +
            "AND a.ruleId = :ruleId ORDER BY a.createdAt DESC")
    List<AlertRecord> findLatestByEquipmentIdAndRuleId(
            @Param("equipmentId") UUID equipmentId,
            @Param("ruleId") UUID ruleId,
            Pageable pageable);

    /**
     * 去重计数：同设备同类型在指定时间后的告警数
     */
    long countByEquipmentIdAndAlertTypeAndCreatedAtAfter(
            UUID equipmentId, String alertType, LocalDateTime createdAt);

    /**
     * 去重查询：同设备同类型在指定时间后的告警列表
     */
    List<AlertRecord> findByEquipmentIdAndAlertTypeAndCreatedAtAfterOrderByCreatedAtAsc(
            UUID equipmentId, String alertType, LocalDateTime createdAt);

    /**
     * 升级检查：查找未确认且超时的告警
     */
    @Query("SELECT a FROM AlertRecord a WHERE a.workspaceId = :workspaceId " +
            "AND a.alertLevel = :alertLevel AND a.acknowledged = false " +
            "AND a.createdAt < :before AND a.suppressed = false " +
            "AND a.escalatedAt IS NULL ORDER BY a.createdAt ASC")
    List<AlertRecord> findUnacknowledgedByAlertLevelAndCreatedAtBefore(
            @Param("workspaceId") UUID workspaceId,
            @Param("alertLevel") String alertLevel,
            @Param("before") LocalDateTime before);

    /**
     * 抑制统计：按工作空间统计抑制告警数
     */
    long countByWorkspaceIdAndSuppressed(UUID workspaceId, Boolean suppressed);

    /**
     * 查询被抑制的告警列表
     */
    List<AlertRecord> findByWorkspaceIdAndSuppressedTrueOrderByCreatedAtDesc(UUID workspaceId);

    /**
     * 按告警组ID查询子告警
     */
    List<AlertRecord> findByAlertGroupIdOrderByCreatedAtAsc(UUID alertGroupId);

    /**
     * 按工作空间和级别查询未抑制告警（用于风险矩阵）
     */
    @Query("SELECT a FROM AlertRecord a WHERE a.workspaceId = :workspaceId " +
            "AND a.suppressed = false AND a.createdAt >= :since " +
            "ORDER BY a.createdAt DESC")
    List<AlertRecord> findActiveAlerts(@Param("workspaceId") UUID workspaceId,
                                       @Param("since") LocalDateTime since);

    /**
     * 按日按级别统计告警趋势
     */
    @Query("SELECT CAST(a.createdAt AS date), a.alertLevel, COUNT(a) FROM AlertRecord a " +
            "WHERE a.workspaceId = :workspaceId AND a.createdAt >= :since " +
            "AND a.suppressed = false " +
            "GROUP BY CAST(a.createdAt AS date), a.alertLevel " +
            "ORDER BY CAST(a.createdAt AS date)")
    List<Object[]> countByDayAndLevel(@Param("workspaceId") UUID workspaceId,
                                      @Param("since") LocalDateTime since);

    /**
     * 按设备统计告警数（TopN）
     */
    @Query("SELECT a.equipmentId, COUNT(a) FROM AlertRecord a " +
            "WHERE a.workspaceId = :workspaceId AND a.createdAt >= :since " +
            "AND a.suppressed = false " +
            "GROUP BY a.equipmentId ORDER BY COUNT(a) DESC")
    List<Object[]> countByEquipment(@Param("workspaceId") UUID workspaceId,
                                    @Param("since") LocalDateTime since);

    /**
     * 平均确认时间（分钟）
     * 使用原生查询，避免 Hibernate 6 对 EXTRACT(EPOCH FROM Duration) 的类型校验失败
     */
    @Query(value = "SELECT AVG(EXTRACT(EPOCH FROM (acknowledged_at - created_at)) / 60) " +
            "FROM alert_record WHERE workspace_id = :workspaceId " +
            "AND acknowledged = true AND acknowledged_at IS NOT NULL " +
            "AND created_at >= :since", nativeQuery = true)
    Double avgAckTimeMinutes(@Param("workspaceId") UUID workspaceId,
                             @Param("since") LocalDateTime since);

    /**
     * 检测告警风暴：单小时告警数
     */
    @Query("SELECT COUNT(a) FROM AlertRecord a WHERE a.workspaceId = :workspaceId " +
            "AND a.createdAt >= :since AND a.suppressed = false")
    long countRecentAlerts(@Param("workspaceId") UUID workspaceId,
                           @Param("since") LocalDateTime since);
}
