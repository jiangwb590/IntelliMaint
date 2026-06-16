package com.llmops.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * AI处理结果DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgeProcessResultDTO {

    /** 结果ID */
    private String id;

    /** 标题 */
    private String title;

    /** 状态：extracted/processing/pending */
    private String status;

    /** 故障现象 */
    private String phenomenon;

    /** 故障原因 */
    private String cause;

    /** 解决方案 */
    private String solution;

    /** 来源（如工单号） */
    private String source;

    /** 置信度 */
    private Double confidence;

    /** 创建时间 */
    private String createdAt;

    /** 标签列表 */
    private List<String> tags;
}
