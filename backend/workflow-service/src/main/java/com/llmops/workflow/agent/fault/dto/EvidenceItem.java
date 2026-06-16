package com.llmops.workflow.agent.fault.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvidenceItem {

    /** 类型：设备手册 / 历史案例 / 知识库 / 系统提示 */
    private String type;

    private String source;

    private String excerpt;

    private Double similarity;
}
