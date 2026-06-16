package com.llmops.workflow.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 工作流执行记录实体
 */
@Data
@Entity
@Table(name = "workflow_executions")
@EntityListeners(AuditingEntityListener.class)
public class WorkflowExecution {

    /**
     * 执行记录ID
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /**
     * 工作流ID
     */
    @Column(name = "workflow_id", nullable = false)
    private UUID workflowId;

    /**
     * 执行状态：running-运行中，completed-已完成，failed-失败，cancelled-已取消
     */
    @Column(name = "status", length = 20)
    private String status = "running";

    /**
     * 输入参数（JSON格式）
     */
    @Lob
    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(name = "inputs", columnDefinition = "text")
    private String inputs;

    /**
     * 输出结果（JSON格式）
     */
    @Lob
    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(name = "outputs", columnDefinition = "text")
    private String outputs;

    /**
     * 执行日志（JSON格式，记录每个节点的执行状态）
     */
    @Lob
    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(name = "execution_log", columnDefinition = "text")
    private String executionLog;

    /**
     * 开始时间
     */
    @Column(name = "started_at")
    private LocalDateTime startedAt;

    /**
     * 结束时间
     */
    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    /**
     * 执行耗时（毫秒）
     */
    @Column(name = "duration_ms")
    private Long durationMs;

    /**
     * 错误信息
     */
    @Lob
    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(name = "error_message", columnDefinition = "text")
    private String errorMessage;

    /**
     * 触发者ID
     */
    @Column(name = "triggered_by")
    private UUID triggeredBy;

    /**
     * 触发类型：manual-手动，schedule-定时，api-API调用
     */
    @Column(name = "trigger_type", length = 20)
    private String triggerType = "manual";

    /**
     * 节点执行状态（JSON格式）
     */
    @Lob
    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(name = "node_states", columnDefinition = "text")
    private String nodeStates;

    /**
     * 创建时间
     */
    @CreatedDate
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}