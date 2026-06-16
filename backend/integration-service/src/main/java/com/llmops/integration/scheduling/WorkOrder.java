package com.llmops.integration.scheduling;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 工单模型
 * 
 * 维护任务的执行实例
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkOrder {

    /**
     * 工单ID
     */
    private UUID id;

    /**
     * 工单编号
     */
    private String orderNumber;

    /**
     * 关联的维护任务ID
     */
    private UUID taskId;

    /**
     * 工单类型
     */
    private MaintenanceTask.TaskType type;

    /**
     * 优先级
     */
    private MaintenanceTask.Priority priority;

    /**
     * 工单状态
     */
    private WorkOrderStatus status;

    /**
     * 设备ID
     */
    private UUID equipmentId;

    /**
     * 设备编码
     */
    private String equipmentCode;

    /**
     * 设备名称
     */
    private String equipmentName;

    /**
     * 设备位置
     */
    private String equipmentLocation;

    /**
     * 维护内容
     */
    private String description;

    /**
     * 维修步骤/SOP
     */
    private List<MaintenanceStep> steps;

    /**
     * 指派人员ID
     */
    private UUID assignedTechnicianId;

    /**
     * 指派人员姓名
     */
    private String assignedTechnicianName;

    /**
     * 计划开始时间
     */
    private LocalDateTime plannedStartTime;

    /**
     * 计划结束时间
     */
    private LocalDateTime plannedEndTime;

    /**
     * 实际开始时间
     */
    private LocalDateTime actualStartTime;

    /**
     * 实际结束时间
     */
    private LocalDateTime actualEndTime;

    /**
     * 所需备件
     */
    private List<PartRequirement> requiredParts;

    /**
     * 实际使用备件
     */
    private List<PartUsage> usedParts;

    /**
     * 维修结果
     */
    private MaintenanceResult result;

    /**
     * 关联故障案例ID
     */
    private UUID faultCaseId;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;

    /**
     * 完成时间
     */
    private LocalDateTime completedAt;

    // ========== SLA 计时字段 ==========

    /** SLA 时长（分钟） */
    private Integer slaDurationMinutes;

    /** SLA 到期时间 */
    private LocalDateTime slaDueTime;

    /** SLA 暂停累计分钟 */
    private Integer slaPausedTotalMinutes;

    /** SLA 状态: ACTIVE / PAUSED / BREACHED / MET */
    private String slaStatus;

    /** SLA 剩余分钟数 */
    private Long slaRemainingMinutes;

    // ========== 验证字段 ==========

    /** 接受时间 */
    private LocalDateTime acceptedAt;

    /** 验证时间 */
    private LocalDateTime verifiedAt;

    /** 验证人ID */
    private UUID verifiedBy;

    /** 验证结果 */
    private VerificationResult verificationResult;

    /** 修前快照 */
    private PreRepairSnapshot preRepairSnapshot;

    /**
     * 备注
     */
    private String notes;

    /**
     * 附件（图片、视频等）
     */
    private List<String> attachments;

    // ==================== 枚举和内部类 ====================

    public enum WorkOrderStatus {
        CREATED("已创建"),
        ASSIGNED("已指派"),
        ACCEPTED("已接受"),
        IN_PROGRESS("进行中"),
        PENDING_PARTS("等待备件"),
        PENDING_APPROVAL("待审批"),
        COMPLETED("已完成"),
        VERIFIED("已验证"),
        CANCELLED("已取消");

        private final String description;

        WorkOrderStatus(String description) {
            this.description = description;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 维护步骤
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MaintenanceStep {
        private int sequence;
        private String description;
        private boolean completed;
        private LocalDateTime completedAt;
        private String completedBy;
        private String notes;
        private List<String> photos;
    }

    /**
     * 备件使用记录
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PartUsage {
        private UUID partId;
        private String partCode;
        private String partName;
        private int quantity;
        private double unitCost;
        private double totalCost;
    }

    /**
     * 维修结果
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MaintenanceResult {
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
    }

    /**
     * 验证结果
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VerificationResult {
        private boolean passed;
        private String verifierName;
        private String verifierComments;
        private Double preRepairScore;
        private Double postRepairScore;
        private java.util.List<SensorComparison> sensorComparisons;
        private LocalDateTime verifiedAt;
    }

    /**
     * 修前修后传感器对比
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SensorComparison {
        private String sensorCode;
        private String sensorName;
        private Double preValue;
        private Double postValue;
        private String unit;
        private boolean normal;
    }

    /**
     * 修前快照摘要
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PreRepairSnapshot {
        private Double healthScore;
        private String healthLevel;
        private LocalDateTime snapshotAt;
    }

    /**
     * 计算工单耗时
     */
    public Integer getDurationMinutes() {
        if (actualStartTime != null && actualEndTime != null) {
            return (int) java.time.Duration.between(actualStartTime, actualEndTime).toMinutes();
        }
        return null;
    }

    /**
     * 是否超时
     */
    public boolean isOverdue(LocalDateTime now) {
        if (status == WorkOrderStatus.COMPLETED || status == WorkOrderStatus.VERIFIED) {
            return false;
        }
        return plannedEndTime != null && now.isAfter(plannedEndTime);
    }

    /**
     * 生成工单编号
     */
    public static String generateOrderNumber() {
        String dateStr = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd")
                .format(LocalDateTime.now());
        String random = String.format("%04d", (int) (Math.random() * 10000));
        return "WO" + dateStr + random;
    }
}
