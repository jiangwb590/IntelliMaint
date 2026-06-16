package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.FaultCase;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface FaultCaseRepository extends JpaRepository<FaultCase, UUID> {

    Optional<FaultCase> findByIdAndWorkspaceId(UUID id, UUID workspaceId);

    List<FaultCase> findByWorkspaceIdOrderByUpdatedAtDesc(UUID workspaceId);

    List<FaultCase> findByWorkspaceIdAndCreatedAtBetween(UUID workspaceId, LocalDateTime startAt, LocalDateTime endAt);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE FaultCase f SET f.workflowExecutionId = :executionId WHERE f.id = :id")
    void updateWorkflowExecutionId(@Param("id") UUID id, @Param("executionId") UUID executionId);

    // 使用原生 SQL 更新诊断结果，更可靠
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE fault_case SET " +
           "diagnosis_confidence = COALESCE(CAST(:confidence AS NUMERIC), diagnosis_confidence), " +
           "diagnosis_explanation = COALESCE(:explanation, diagnosis_explanation), " +
           "agent_call_chain = COALESCE(:agentCallChain, agent_call_chain), " +
           "updated_at = NOW() " +
           "WHERE id = :id", nativeQuery = true)
    int updateDiagnosisResultNative(@Param("id") UUID id,
                                    @Param("confidence") BigDecimal confidence,
                                    @Param("explanation") String explanation,
                                    @Param("agentCallChain") String agentCallChain);

    // 统计设备指定时间后的故障数量
    Integer countByEquipmentIdAndCreatedAtAfter(UUID equipmentId, LocalDateTime createdAt);

    // 统计工作空间下的故障案例数量
    long countByWorkspaceId(UUID workspaceId);

    // 统计工作空间下指定状态的故障案例数量
    long countByWorkspaceIdAndStatus(UUID workspaceId, String status);
    
    // 查找设备指定状态的故障案例（用于检查是否已有待处理案例）
    List<FaultCase> findByEquipmentIdAndStatusIn(UUID equipmentId, List<String> statuses);

    // 按工作空间和状态查询
    List<FaultCase> findByWorkspaceIdAndStatus(UUID workspaceId, String status);

    // 按工作空间和设备查询（按创建时间降序）
    List<FaultCase> findByWorkspaceIdAndEquipmentIdOrderByCreatedAtDesc(UUID workspaceId, UUID equipmentId);
}
