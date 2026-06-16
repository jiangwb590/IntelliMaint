package com.llmops.integration.entity;

import com.llmops.integration.scheduling.MaintenanceTask;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 工单实体
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "work_order")
public class WorkOrderEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "order_number", unique = true, nullable = false, length = 50)
    private String orderNumber;

    @Column(name = "task_id")
    private UUID taskId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", length = 30)
    private MaintenanceTask.TaskType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", length = 20)
    private MaintenanceTask.Priority priority;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 30)
    private WorkOrderStatus status;

    @Column(name = "equipment_id")
    private UUID equipmentId;

    @Column(name = "equipment_code", length = 50)
    private String equipmentCode;

    @Column(name = "equipment_name", length = 200)
    private String equipmentName;

    @Column(name = "equipment_location", length = 200)
    private String equipmentLocation;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "steps", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private List<StepJson> steps;

    @Column(name = "assigned_technician_id")
    private UUID assignedTechnicianId;

    @Column(name = "assigned_technician_name", length = 100)
    private String assignedTechnicianName;

    @Column(name = "planned_start_time")
    private LocalDateTime plannedStartTime;

    @Column(name = "planned_end_time")
    private LocalDateTime plannedEndTime;

    @Column(name = "actual_start_time")
    private LocalDateTime actualStartTime;

    @Column(name = "actual_end_time")
    private LocalDateTime actualEndTime;

    @Column(name = "required_parts", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private List<PartJson> requiredParts;

    @Column(name = "used_parts", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private List<PartUsageJson> usedParts;

    @Column(name = "result", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private ResultJson result;

    @Column(name = "fault_case_id")
    private UUID faultCaseId;

    // ========== SOP 进度字段 ==========

    @Column(name = "sop_progress")
    private Integer sopProgress = 0;

    @Column(name = "sop_total_steps")
    private Integer sopTotalSteps = 0;

    @Column(name = "sop_completed_steps")
    private Integer sopCompletedSteps = 0;

    // ========== 诊断结果字段（从故障案例传递） ==========

    /** 诊断结论 */
    @Column(name = "diagnosis_result", columnDefinition = "TEXT")
    private String diagnosisResult;

    /** 诊断置信度（0.00 ~ 1.00） */
    @Column(name = "diagnosis_confidence")
    private Double diagnosisConfidence;

    /** 诊断推理过程 */
    @Column(name = "diagnosis_explanation", columnDefinition = "TEXT")
    private String diagnosisExplanation;

    /** 知识引用（来源文档/历史案例） */
    @Column(name = "citations", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private List<CitationJson> citations;

    // ========== SLA 计时字段 ==========

    @Column(name = "sla_duration_minutes")
    private Integer slaDurationMinutes;

    @Column(name = "sla_due_time")
    private LocalDateTime slaDueTime;

    @Column(name = "sla_paused_at")
    private LocalDateTime slaPausedAt;

    @Column(name = "sla_paused_total_minutes")
    private Integer slaPausedTotalMinutes;

    @Column(name = "sla_status", length = 20)
    private String slaStatus;

    // ========== 验证相关字段 ==========

    @Column(name = "accepted_at")
    private LocalDateTime acceptedAt;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "verified_by")
    private UUID verifiedBy;

    @Column(name = "verification_result", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private VerificationResultJson verificationResult;

    @Column(name = "pre_repair_snapshot", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private EquipmentSnapshotJson preRepairSnapshot;

    // ========== 扩展字段 ==========

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "attachments", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> attachments;

    @Column(name = "workspace_id")
    private UUID workspaceId;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    public enum WorkOrderStatus {
        CREATED, ASSIGNED, ACCEPTED, IN_PROGRESS, PENDING_PARTS, PENDING_APPROVAL, COMPLETED, VERIFIED, CANCELLED
    }

    public enum SlaStatus {
        ACTIVE, PAUSED, BREACHED, MET
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StepJson {
        private int sequence;
        private String description;
        private boolean completed;
        private LocalDateTime completedAt;
        private String completedBy;
        private String notes;
        private List<String> photos;
        /** 详细说明 */
        private String detail;
        /** 预期结果 */
        private String expectedResult;
        /** 验证方式: MANUAL_CONFIRM, PHOTO_UPLOAD, SENSOR_READING */
        private String verificationMethod;
        /** 所需工具 */
        private List<String> toolsRequired;
        /** 预计耗时（分钟） */
        private Integer estimatedMinutes;
        /** 是否必须 */
        private Boolean mandatory;
        /** 权重（用于进度计算） */
        private Double weight;
        /** 来源: RAG, TEMPLATE, LLM */
        private String source;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PartJson {
        private String partId;
        private String partCode;
        private String partName;
        private int quantity;
        private boolean required;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PartUsageJson {
        private String partId;
        private String partCode;
        private String partName;
        private int quantity;
        private double unitCost;
        private double totalCost;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResultJson {
        private boolean successful;
        private String rootCause;
        private String solution;
        private String recommendations;
        private int actualDurationMinutes;
        private double laborCost;
        private double partsCost;
        private double totalCost;
        private String technicianSignature;
        private String supervisorSignature;
        private SignatureTimestampsJson signatureTimestamps;
    }

    /**
     * 签字时间戳
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SignatureTimestampsJson {
        private String technicianSignedAt;
        private String supervisorSignedAt;
    }

    /**
     * 知识引用（诊断来源）
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CitationJson {
        private String type;
        private String source;
        private String excerpt;
        private Double similarity;
    }

    /**
     * 验证结果
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VerificationResultJson {
        private boolean passed;
        private String verifierName;
        private String verifierComments;
        private Double preRepairScore;
        private Double postRepairScore;
        private List<SensorComparisonJson> sensorComparisons;
        private LocalDateTime verifiedAt;
    }

    /**
     * 修前/修后传感器对比
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SensorComparisonJson {
        private String sensorCode;
        private String sensorName;
        private Double preValue;
        private Double postValue;
        private String unit;
        private Double thresholdMin;
        private Double thresholdMax;
        private boolean normal;
    }

    /**
     * 设备快照（修前数据）
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EquipmentSnapshotJson {
        private Double healthScore;
        private String healthLevel;
        private List<SensorReadingJson> sensorReadings;
        private LocalDateTime snapshotAt;
    }

    /**
     * 传感器读数快照
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SensorReadingJson {
        private String sensorCode;
        private Double value;
        private String unit;
        private boolean abnormal;
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        }
        if (status == null) {
            status = WorkOrderStatus.CREATED;
        }
        if (orderNumber == null) {
            orderNumber = generateOrderNumber();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public static String generateOrderNumber() {
        String dateStr = String.format("%tY%<tm%<td", LocalDateTime.now());
        String random = String.format("%04d", (int) (Math.random() * 10000));
        return "WO" + dateStr + random;
    }
}
