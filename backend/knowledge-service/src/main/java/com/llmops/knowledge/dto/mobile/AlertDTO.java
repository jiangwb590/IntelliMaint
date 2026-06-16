package com.llmops.knowledge.dto.mobile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 移动端告警 DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AlertDTO {

    private String id;

    /** 告警级别: high/medium/low/resolved */
    private String level;

    /** 级别标签颜色 */
    private String tagColor;

    /** 级别文字 */
    private String levelText;

    /** 设备名称 */
    private String equipment;

    /** 告警标题 */
    private String title;

    /** 位置 */
    private String location;

    /** 设备型号 */
    private String model;

    /** 实际值 */
    private String actual;

    /** 阈值 */
    private String threshold;

    /** 持续时间 */
    private String duration;

    /** AI诊断结果 */
    private String aiDiagnosis;

    /** 可执行操作 */
    private List<Action> actions;

    /** 时间 */
    private String time;

    /** 来源 */
    private String source;

    /** 关联故障案例ID */
    private String faultCaseId;

    /** 关联设备ID */
    private String equipmentId;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Action {
        private String text;
        private String btn;
    }
}
