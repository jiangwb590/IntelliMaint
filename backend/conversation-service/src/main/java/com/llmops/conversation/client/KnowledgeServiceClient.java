package com.llmops.conversation.client;

import com.llmops.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 知识库服务 Feign 客户端
 */
@FeignClient(name = "knowledge-service", contextId = "knowledgeClient", url = "${knowledge-service.url}")
public interface KnowledgeServiceClient {

    /**
     * 批量检索知识库
     */
    @PostMapping("/knowledge-bases/batch-search")
    Result<List<SearchResult>> batchSearch(
            @RequestParam("knowledgeBaseIds") List<String> knowledgeBaseIds,
            @RequestParam("query") String query,
            @RequestParam("topK") int topK
    );

    /**
     * 检索结果
     */
    record SearchResult(
            UUID id,
            UUID documentId,
            UUID knowledgeBaseId,
            String documentName,
            String content,
            Integer chunkIndex,
            Double score,
            Map<String, Object> metadata
    ) {}
}
