package com.llmops.workflow.repository;

import com.llmops.workflow.entity.WorkflowExecutionLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface WorkflowExecutionLogRepository extends JpaRepository<WorkflowExecutionLog, UUID> {

    /**
     * 查询执行的所有日志
     */
    List<WorkflowExecutionLog> findByExecutionIdOrderByCreatedAtAsc(UUID executionId);

    /**
     * 查询指定节点的日志
     */
    List<WorkflowExecutionLog> findByExecutionIdAndNodeIdOrderByCreatedAtAsc(UUID executionId, String nodeId);

    /**
     * 查询最后一条节点日志
     */
    Optional<WorkflowExecutionLog> findFirstByExecutionIdAndNodeIdOrderByCreatedAtDesc(UUID executionId, String nodeId);

    /**
     * 统计执行的错误数
     */
    @Query("SELECT COUNT(l) FROM WorkflowExecutionLog l WHERE l.executionId = :executionId AND l.status = 'failed'")
    Long countErrorsByExecutionId(@Param("executionId") UUID executionId);

    /**
     * 获取执行的总耗时
     */
    @Query("SELECT SUM(l.durationMs) FROM WorkflowExecutionLog l WHERE l.executionId = :executionId")
    Long sumDurationByExecutionId(@Param("executionId") UUID executionId);

    /**
     * 查询需要重试的日志
     */
    List<WorkflowExecutionLog> findByExecutionIdAndStatusAndRetryCountLessThan(
            UUID executionId, String status, Integer maxRetries);
}
