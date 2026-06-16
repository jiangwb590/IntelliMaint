package com.llmops.workflow.repository;

import com.llmops.workflow.entity.WorkflowExecutionTrace;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface WorkflowExecutionTraceRepository extends JpaRepository<WorkflowExecutionTrace, UUID> {

    /**
     * 查询执行的完整路径
     */
    List<WorkflowExecutionTrace> findByExecutionIdOrderBySequenceAsc(UUID executionId);

    /**
     * 获取最后序号
     */
    default Integer getNextSequence(UUID executionId) {
        List<WorkflowExecutionTrace> traces = findByExecutionIdOrderBySequenceAsc(executionId);
        if (traces.isEmpty()) {
            return 1;
        }
        return traces.get(traces.size() - 1).getSequence() + 1;
    }
}
