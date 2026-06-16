package com.llmops.knowledge.mq.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 设备告警事件消息体
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AlarmEventDTO {

    /** 设备ID */
    private String equipmentId;

    /** 告警码 */
    private String alarmCode;

    /** 告警信息 */
    private String alarmMessage;

    /** 严重程度 HIGH / MEDIUM / LOW */
    private String severity;

    /** 工作空间ID */
    private String workspaceId;

    /** 告警发生时间 */
    private LocalDateTime occurredAt;

    /** 幂等键（用于去重），默认 equipmentId:alarmCode */
    private String idempotentKey;
}
