package com.llmops.knowledge.dto;

import lombok.Data;

/**
 * 文档处理配置
 */
@Data
public class DocumentProcessConfig {
    
    /**
     * 分段模式: auto(自动), custom(自定义)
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
     * 分隔符（自定义模式）
     */
    private String separator;
    
    /**
     * 最大长度（自定义模式）
     */
    private Integer maxLength = 1000;
}
