package com.llmops.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * AI分析洞察DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiInsightDTO {

    /** 洞察类型: danger(紧急) / warning(警告) / info(建议) */
    private String type;

    /** 洞察标题 */
    private String title;

    /** 洞察内容 */
    private String content;

    /** 建议操作 */
    private String action;
}
