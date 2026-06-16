package com.llmops.knowledge.dto;

import lombok.Data;

/**
 * 重新分片请求
 */
@Data
public class RechunkRequest {

    /**
     * 分段模式：auto - 自动分段，custom - 自定义分段
     */
    private String segmentMode;

    /**
     * 分段长度（自动分段模式）
     */
    private Integer chunkSize;

    /**
     * 分段重叠（自动分段模式）
     */
    private Integer chunkOverlap;

    /**
     * 分隔符（自定义分段模式）
     */
    private String separator;

    /**
     * 最大分段长度（自定义分段模式）
     */
    private Integer maxLength;
}
