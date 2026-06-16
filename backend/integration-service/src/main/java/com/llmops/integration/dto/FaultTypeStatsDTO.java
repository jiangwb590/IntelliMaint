package com.llmops.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 故障类型统计
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FaultTypeStatsDTO {

    /** 故障类型名称 */
    private String typeName;

    /** 故障数量 */
    private Integer count;

    /** 占比百分比 */
    private Double percentage;
}
