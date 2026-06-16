package com.llmops.knowledge.dto;

import lombok.Data;

/**
 * 分块预览请求
 */
@Data
public class ChunkPreviewRequest {
    /**
     * 需要预览分块的文本内容
     */
    private String content;
    
    /**
     * 分段模式：auto（自动）或 custom（自定义）
     */
    private String segmentMode = "auto";
    
    /**
     * 分块大小（自动模式）
     */
    private Integer chunkSize = 1000;
    
    /**
     * 分块重叠大小（自动模式）
     */
    private Integer chunkOverlap = 200;
    
    /**
     * 自定义分隔符（自定义模式）
     */
    private String separator;
    
    /**
     * 最大分块长度（自定义模式）
     */
    private Integer maxLength = 1000;
}
