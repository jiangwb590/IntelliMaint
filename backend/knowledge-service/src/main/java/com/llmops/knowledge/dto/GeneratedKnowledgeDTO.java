package com.llmops.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 生成的知识条目DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GeneratedKnowledgeDTO {

    /** 条目ID */
    private String id;

    /** 标题 */
    private String title;

    /** 描述 */
    private String description;

    /** 类型：sop/case/rule */
    private String type;

    /** 标签 */
    private List<String> tags;

    /** 创建时间 */
    private String createdAt;
}
