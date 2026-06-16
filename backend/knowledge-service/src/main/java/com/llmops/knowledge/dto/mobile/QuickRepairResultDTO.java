package com.llmops.knowledge.dto.mobile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * 快速报修结果 DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuickRepairResultDTO {

    /**
     * 故障案例ID
     */
    private UUID faultCaseId;

    /**
     * 工单编号
     */
    private String caseNumber;

    /**
     * 设备名称
     */
    private String equipmentName;

    /**
     * 当前状态
     */
    private String status;

    /**
     * 是否已触发诊断
     */
    private Boolean diagnosisTriggered;

    /**
     * 预计响应时间（分钟）
     */
    private Integer estimatedResponseMinutes;

    /**
     * 提示消息
     */
    private String message;
}
