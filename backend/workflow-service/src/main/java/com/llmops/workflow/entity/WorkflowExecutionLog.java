package com.llmops.workflow.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * 工作流执行日志 - 详细的节点级执行记录
 */
@Data
@Entity
@Table(name = "workflow_execution_logs", indexes = {
    @Index(name = "idx_execution", columnList = "execution_id"),
    @Index(name = "idx_execution_node", columnList = "execution_id, node_id"),
    @Index(name = "idx_status", columnList = "status"),
    @Index(name = "idx_created_at", columnList = "created_at")
})
public class WorkflowExecutionLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "execution_id", nullable = false)
    private UUID executionId;

    @Column(name = "node_id", nullable = false, length = 100)
    private String nodeId;

    @Column(name = "node_type", length = 50)
    private String nodeType;

    @Column(name = "node_name", length = 200)
    private String nodeName;

    @Column(name = "status", length = 20, nullable = false)
    private String status; // pending, running, completed, failed, skipped

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "inputs", columnDefinition = "json")
    private Map<String, Object> inputs;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "outputs", columnDefinition = "json")
    private Map<String, Object> outputs;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "error_info", columnDefinition = "json")
    private Map<String, Object> errorInfo;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "duration_ms")
    private Long durationMs;

    @Column(name = "retry_count")
    private Integer retryCount = 0;

    @Column(name = "retry_of")
    private UUID retryOf; // 如果是重试，指向原日志ID

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
