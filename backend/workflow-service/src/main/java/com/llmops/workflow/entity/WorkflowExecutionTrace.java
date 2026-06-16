package com.llmops.workflow.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * 工作流执行路径追踪 - 记录完整的执行路径
 */
@Data
@Entity
@Table(name = "workflow_execution_traces", indexes = {
    @Index(name = "idx_wf_trace_exec", columnList = "execution_id"),
    @Index(name = "idx_wf_trace_exec_seq", columnList = "execution_id, sequence")
})
public class WorkflowExecutionTrace {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "execution_id", nullable = false)
    private UUID executionId;

    @Column(name = "sequence", nullable = false)
    private Integer sequence;

    @Column(name = "node_id", nullable = false, length = 100)
    private String nodeId;

    @Column(name = "event_type", length = 20, nullable = false)
    private String eventType; // node_start, node_complete, node_fail, condition_branch, parallel_fork, parallel_join

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "event_data")
    private Map<String, Object> eventData;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
