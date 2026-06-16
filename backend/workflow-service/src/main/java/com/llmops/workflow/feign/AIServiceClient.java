package com.llmops.workflow.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

/**
 * AI服务Feign客户端
 */
@FeignClient(name = "ai-service", url = "${ai-service.url:http://localhost:8086}", fallbackFactory = AIServiceFallbackFactory.class)
public interface AIServiceClient {

    /**
     * 对话接口
     */
    @PostMapping("/api/v1/ai/chat")
    Map<String, Object> chat(@RequestBody Map<String, Object> request);
}
