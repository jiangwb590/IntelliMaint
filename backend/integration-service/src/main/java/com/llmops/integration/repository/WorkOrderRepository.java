package com.llmops.integration.repository;

import com.llmops.integration.entity.WorkOrderEntity;
import com.llmops.integration.entity.WorkOrderEntity.WorkOrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface WorkOrderRepository extends JpaRepository<WorkOrderEntity, UUID> {

    List<WorkOrderEntity> findByStatus(WorkOrderStatus status);

    List<WorkOrderEntity> findByAssignedTechnicianId(UUID technicianId);

    List<WorkOrderEntity> findByEquipmentId(UUID equipmentId);

    List<WorkOrderEntity> findByFaultCaseId(UUID faultCaseId);

    List<WorkOrderEntity> findByWorkspaceId(UUID workspaceId);

    Optional<WorkOrderEntity> findByOrderNumber(String orderNumber);

    long countByStatus(WorkOrderStatus status);

    long countByWorkspaceIdAndStatus(UUID workspaceId, WorkOrderStatus status);

    List<WorkOrderEntity> findByStatusIn(List<WorkOrderStatus> statuses);

    boolean existsByAssignedTechnicianIdAndStatusIn(UUID technicianId, List<WorkOrderStatus> statuses);

    // 按日期范围查询
    @Query("SELECT wo FROM WorkOrderEntity wo WHERE wo.workspaceId = :workspaceId " +
           "AND wo.createdAt >= :startDate AND wo.createdAt <= :endDate")
    List<WorkOrderEntity> findByWorkspaceIdAndDateRange(
            @Param("workspaceId") UUID workspaceId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate);

    // 按日期范围统计
    @Query("SELECT COUNT(wo) FROM WorkOrderEntity wo WHERE wo.workspaceId = :workspaceId " +
           "AND wo.createdAt >= :startDate AND wo.createdAt <= :endDate")
    long countByWorkspaceIdAndDateRange(
            @Param("workspaceId") UUID workspaceId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate);

    // 按日期统计每日工单数量
    @Query("SELECT FUNCTION('DATE', wo.createdAt) as date, COUNT(wo) as count " +
           "FROM WorkOrderEntity wo WHERE wo.workspaceId = :workspaceId " +
           "AND wo.createdAt >= :startDate AND wo.createdAt <= :endDate " +
           "GROUP BY FUNCTION('DATE', wo.createdAt) ORDER BY FUNCTION('DATE', wo.createdAt)")
    List<Object[]> countDailyByWorkspaceIdAndDateRange(
            @Param("workspaceId") UUID workspaceId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate);

    // 按状态统计
    @Query("SELECT wo.status, COUNT(wo) FROM WorkOrderEntity wo WHERE wo.workspaceId = :workspaceId " +
           "AND wo.createdAt >= :startDate AND wo.createdAt <= :endDate " +
           "GROUP BY wo.status")
    List<Object[]> countByStatusAndDateRange(
            @Param("workspaceId") UUID workspaceId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate);
}
