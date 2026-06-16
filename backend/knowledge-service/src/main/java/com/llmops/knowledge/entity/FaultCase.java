package com.llmops.knowledge.entity;

import com.llmops.common.web.base.BaseEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "fault_case", indexes = {
        @Index(name = "idx_fault_case_workspace", columnList = "workspace_id"),
        @Index(name = "idx_fault_case_equipment", columnList = "equipment_id"),
        @Index(name = "idx_fault_case_status", columnList = "status")
})
public class FaultCase extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "equipment_id", nullable = false)
    private UUID equipmentId;

    @Column(name = "diagnosis_request_id")
    private UUID diagnosisRequestId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "status", nullable = false, length = 40)
    private String status = "PENDING_DIAGNOSIS";

    @Column(name = "risk_level", length = 20)
    private String riskLevel = "MEDIUM";

    @Column(name = "sop_progress")
    private Integer sopProgress = 0;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "sop_steps")
    private List<Map<String, Object>> sopSteps;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "recommended_parts")
    private List<String> recommendedParts;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "citations")
    private List<Map<String, Object>> citations;

    @Column(name = "workflow_execution_id")
    private UUID workflowExecutionId;

    /** 诊断置信度（0.00 ~ 1.00） */
    @Column(name = "diagnosis_confidence", precision = 5, scale = 4)
    private BigDecimal diagnosisConfidence;

    /** 诊断解释说明 */
    @Column(name = "diagnosis_explanation", columnDefinition = "TEXT")
    private String diagnosisExplanation;

    /** 智能体调用链（JSON 字符串） */
    @Column(name = "agent_call_chain", columnDefinition = "TEXT")
    private String agentCallChain;

    /** 诊断评分（1-5） */
    @Column(name = "diagnosis_rating")
    private Integer diagnosisRating;

    /** 关联的工单ID（一键派工后生成） */
    @Column(name = "work_order_id")
    private UUID workOrderId;

    /** 知识处理状态：PENDING-待处理, CONFIRMED-已入库, IGNORED-已忽略 */
    @Column(name = "knowledge_process_status", length = 20)
    private String knowledgeProcessStatus = "PENDING";
}
