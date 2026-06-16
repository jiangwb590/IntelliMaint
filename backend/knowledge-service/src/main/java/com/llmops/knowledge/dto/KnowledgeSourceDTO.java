package com.llmops.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 知识来源DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgeSourceDTO {

    /** 来源ID */
    private String id;

    /** 来源名称 */
    private String name;

    /** 来源图标 */
    private String icon;

    /** 待处理数量 */
    private Integer pendingCount;

    /** 是否活跃 */
    private Boolean active;
}
