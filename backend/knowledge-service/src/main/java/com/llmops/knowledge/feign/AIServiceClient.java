package com.llmops.knowledge.feign;

import com.llmops.common.result.Result;
import com.llmops.knowledge.dto.EmbeddingRequest;
import com.llmops.knowledge.dto.EmbeddingResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

/**
 * AI服务Feign客户端
 */
@FeignClient(name = "ai-service", path = "/api/v1/ai", fallbackFactory = AIServiceFallbackFactory.class)
public interface AIServiceClient {

    /**
     * 文本向量化
     */
    @PostMapping("/embed")
    Result<EmbeddingResponse> embed(@RequestBody EmbeddingRequest request);
}
