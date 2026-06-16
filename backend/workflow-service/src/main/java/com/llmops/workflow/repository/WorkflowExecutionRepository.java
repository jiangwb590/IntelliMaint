package com.llmops.workflow.repository;

import com.llmops.workflow.entity.WorkflowExecution;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 工作流执行记录 Repository
 */
@Repository
public interface WorkflowExecutionRepository extends JpaRepository<WorkflowExecution, UUID> {

    /**
     * 根据工作流ID查询执行记录（分页）
     */
    Page<WorkflowExecution> findByWorkflowIdOrderByStartedAtDesc(UUID workflowId, Pageable pageable);

    /**
     * 根据工作流ID和状态查询执行记录
     */
    List<WorkflowExecution> findByWorkflowIdAndStatus(UUID workflowId, String status);

    /**
     * 查询最新的执行记录
     */
    Optional<WorkflowExecution> findFirstByWorkflowIdOrderByStartedAtDesc(UUID workflowId);

    /**
     * 统计工作流的执行次数
     */
    long countByWorkflowId(UUID workflowId);

    /**
     * 统计工作流的成功执行次数
     */
    long countByWorkflowIdAndStatus(UUID workflowId, String status);
}