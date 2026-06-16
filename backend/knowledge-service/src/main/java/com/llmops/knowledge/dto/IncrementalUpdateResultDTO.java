package com.llmops.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * 增量更新结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncrementalUpdateResultDTO {
    /**
     * 文档ID
     */
    private UUID documentId;
    
    /**
     * 是否成功
     */
    private boolean success;
    
    /**
     * 是否跳过（内容未变化）
     */
    private boolean skipped;
    
    /**
     * 结果消息
     */
    private String message;
    
    /**
     * 复用的分块数量
     */
    private int reusedCount;
    
    /**
     * 新增的分块数量
     */
    private int createdCount;
    
    /**
     * 删除的分块数量
     */
    private int deletedCount;
}
