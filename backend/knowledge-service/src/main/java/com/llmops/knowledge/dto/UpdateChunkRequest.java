package com.llmops.knowledge.dto;

import lombok.Data;
import java.util.List;

/**
 * 更新分片请求
 */
@Data
public class UpdateChunkRequest {

    /**
     * 分片内容
     */
    private String content;

    /**
     * 关键词列表
     */
    private List<String> keywords;

    /**
     * 是否启用
     */
    private Boolean enabled;
}
