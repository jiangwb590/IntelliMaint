package com.llmops.common.feign;

import com.llmops.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 知识库服务 Feign 客户端
 * 用于 App 服务调用知识库服务进行 RAG 检索
 */
@FeignClient(name = "knowledge-service", contextId = "knowledgeServiceClient")
public interface KnowledgeServiceClient {

    /**
     * 搜索知识库
     *
     * @param knowledgeBaseId 知识库ID
     * @param query 查询文本
     * @param topK 返回结果数量
     * @return 搜索结果列表
     */
    @PostMapping("/api/v1/knowledge-bases/{knowledgeBaseId}/search")
    Result<List<SearchResult>> search(
            @PathVariable("knowledgeBaseId") UUID knowledgeBaseId,
            @RequestBody SearchRequest request);

    /**
     * 批量搜索多个知识库
     *
     * @param knowledgeBaseIds 知识库ID列表
     * @param query 查询文本
     * @param topK 每个知识库返回结果数量
     * @return 搜索结果列表
     */
    @PostMapping("/api/v1/knowledge-bases/batch-search")
    Result<List<SearchResult>> batchSearch(
            @RequestParam("knowledgeBaseIds") List<UUID> knowledgeBaseIds,
            @RequestParam("query") String query,
            @RequestParam(value = "topK", defaultValue = "5") int topK);

    /**
     * 搜索请求
     */
    record SearchRequest(
            String query,
            String searchType,
            Integer topK,
            Double threshold,
            Double vectorWeight,
            Boolean rerankEnabled,
            String rerankModel
    ) {
        public static SearchRequest simple(String query, int topK) {
            return new SearchRequest(query, "hybrid", topK, null, null, null, null);
        }

        public static SearchRequest vector(String query, int topK, double threshold) {
            return new SearchRequest(query, "vector", topK, threshold, null, null, null);
        }
    }

    /**
     * 搜索结果
     */
    record SearchResult(
            UUID id,
            UUID documentId,
            String content,
            Double score,
            Map<String, Object> metadata
    ) {}
}
