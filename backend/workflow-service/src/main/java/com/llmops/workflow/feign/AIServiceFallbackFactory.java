package com.llmops.workflow.feign;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * AI服务降级工厂
 */
@Slf4j
@Component
public class AIServiceFallbackFactory implements FallbackFactory<AIServiceClient> {

    @Override
    public AIServiceClient create(Throwable cause) {
        log.error("AI服务调用失败，执行降级", cause);

        return new AIServiceClient() {
            @Override
            public Map<String, Object> chat(Map<String, Object> request) {
                log.warn("使用降级AI服务");
                Map<String, Object> response = new HashMap<>();
                response.put("content", "AI服务暂不可用，这是降级回复");
                response.put("inputTokens", 0);
                response.put("outputTokens", 0);
                return response;
            }
        };
    }
}
