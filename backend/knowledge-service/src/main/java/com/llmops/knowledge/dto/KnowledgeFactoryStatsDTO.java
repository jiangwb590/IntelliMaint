package com.llmops.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * AI知识工厂统计数据
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgeFactoryStatsDTO {

    /** 知识条目总数 */
    private Long totalKnowledgeCount;

    /** SOP文档数 */
    private Long sopDocumentCount;

    /** 故障案例数 */
    private Long faultCaseCount;

    /** 今日处理进度 */
    private Integer todayProgress;

    /** 今日目标数 */
    private Integer todayTarget;
}
