package com.llmops.knowledge.dto.mobile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 工单摘要 DTO（移动端列表用）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkOrderSummaryDTO {

    private UUID id;

    /**
     * 工单编号
     */
    private String caseNumber;

    /**
     * 标题
     */
    private String title;

    /**
     * 设备名称
     */
    private String equipmentName;

    /**
     * 设备编码
     */
    private String equipmentCode;

    /**
     * 状态
     */
    private String status;

    /**
     * 状态显示文本
     */
    private String statusText;

    /**
     * 优先级/风险等级
     */
    private String riskLevel;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 截止时间
     */
    private LocalDateTime dueAt;

    /**
     * 是否超时
     */
    private Boolean isOverdue;

    /**
     * SOP 进度百分比
     */
    private Integer sopProgress;

    /**
     * 是否有待处理的人工审批
     */
    private Boolean hasPendingApproval;
}
