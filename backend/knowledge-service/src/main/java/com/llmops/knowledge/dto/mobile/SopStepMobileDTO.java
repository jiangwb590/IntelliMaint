package com.llmops.knowledge.dto.mobile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * SOP 步骤 DTO（移动端）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SopStepMobileDTO {

    /**
     * 步骤序号
     */
    private Integer seq;

    /**
     * 操作动作
     */
    private String action;

    /**
     * 详细说明
     */
    private String detail;

    /**
     * 预期结果
     */
    private String expectedResult;

    /**
     * 验证方式: MANUAL_CONFIRM, PHOTO_UPLOAD, SENSOR_READING
     */
    private String verificationMethod;

    /**
     * 所需工具
     */
    private String[] toolsRequired;

    /**
     * 预计耗时（分钟）
     */
    private Integer estimatedMinutes;

    /**
     * 是否必须
     */
    private Boolean mandatory;

    /**
     * 权重
     */
    private Integer weight;

    /**
     * 是否已完成
     */
    private Boolean done;

    /**
     * 完成时间
     */
    private String doneAt;

    /**
     * 来源: RAG, TEMPLATE, LLM
     */
    private String source;

    /**
     * 显示文本（用于展示）
     */
    private String displayText;
}
