package com.llmops.knowledge.dto;

import lombok.Data;

/**
 * 搜索请求DTO
 */
@Data
public class SearchRequest {

    /**
     * 搜索查询
     */
    private String query;

    /**
     * 搜索类型: vector(向量), text(全文), hybrid(混合)
     */
    private String searchType = "hybrid";

    /**
     * 返回结果数量
     */
    private Integer topK = 5;

    /**
     * 相似度阈值 (0-1)
     */
    private Double threshold = 0.7;
    
    /**
     * 混合检索时向量检索的权重 (0-1)
     * 文本检索权重 = 1 - vectorWeight
     * 默认 0.6，即向量检索权重 60%，文本检索权重 40%
     */
    private Double vectorWeight = 0.6;
    
    /**
     * 是否启用重排序
     */
    private Boolean rerankEnabled = false;
    
    /**
     * 重排序模型
     */
    private String rerankModel;
}
