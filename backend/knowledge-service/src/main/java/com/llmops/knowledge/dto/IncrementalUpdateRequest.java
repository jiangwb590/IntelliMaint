package com.llmops.knowledge.dto;

import lombok.Data;

/**
 * 增量更新请求
 */
@Data
public class IncrementalUpdateRequest {
    /**
     * 新的文档内容
     */
    private String content;
    
    /**
     * 处理配置
     */
    private DocumentProcessConfig config;
}
