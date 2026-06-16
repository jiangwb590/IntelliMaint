package com.llmops.integration.scheduling;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * 备件需求
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PartRequirement {

    /**
     * 备件ID
     */
    private UUID partId;

    /**
     * 备件编码
     */
    private String partCode;

    /**
     * 备件名称
     */
    private String partName;

    /**
     * 需求数量
     */
    private int quantity;

    /**
     * 是否必需（如果缺货能否使用替代品）
     */
    private boolean required;

    /**
     * 替代品ID列表
     */
    private java.util.List<UUID> alternativePartIds;
}
