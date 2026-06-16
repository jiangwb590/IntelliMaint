package com.llmops.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 分块预览结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChunkPreviewDTO {
    /**
     * 分块列表
     */
    private List<ChunkItem> chunks;
    
    /**
     * 总分块数
     */
    private Integer totalChunks;
    
    /**
     * 原始文本字符数
     */
    private Integer totalChars;
    
    /**
     * 平均分块字符数
     */
    private Double avgChunkSize;
    
    /**
     * 使用的分块模式
     */
    private String segmentMode;
    
    /**
     * 分块参数摘要
     */
    private String configSummary;
    
    /**
     * 单个分块信息
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChunkItem {
        /**
         * 分块索引
         */
        private Integer index;
        
        /**
         * 分块内容
         */
        private String content;
        
        /**
         * 字符数
         */
        private Integer charCount;
        
        /**
         * 预估 token 数
         */
        private Integer tokenCount;
    }
}
