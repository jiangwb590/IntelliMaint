package com.llmops.integration.client;

import com.llmops.common.result.Result;
import feign.Logger;
import feign.Request;
import feign.Retryer;
import org.springframework.context.annotation.Bean;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.List;
import java.util.UUID;

/**
 * AI服务Feign客户端 - LLM调用需要较长超时
 */
@FeignClient(name = "ai-service", configuration = AIServiceClient.AIFeignConfig.class)
public interface AIServiceClient {

    /**
     * 工作空间对话补全
     */
    @PostMapping("/ai/internal/chat")
    Result<ChatResponse> chatWithWorkspace(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @RequestBody ChatRequest request);

    /** LLM调用专用Feign配置 - 长超时、不重试、全量日志 */
    class AIFeignConfig {
        @Bean
        public Request.Options aiRequestOptions() {
            return new Request.Options(10, java.util.concurrent.TimeUnit.SECONDS,
                                       120, java.util.concurrent.TimeUnit.SECONDS, true);
        }

        @Bean
        public Retryer aiRetryer() {
            return Retryer.NEVER_RETRY;
        }

        @Bean
        public Logger.Level feignLoggerLevel() {
            return Logger.Level.FULL;
        }
    }

    // DTO Classes

    record ChatRequest(
        String model,
        List<Message> messages,
        Double temperature,
        Integer maxTokens,
        Boolean stream
    ) {
        public record Message(String role, String content) {}
    }

    record ChatResponse(
        String id,
        String model,
        List<Choice> choices,
        Usage usage,
        Long created
    ) {
        public String content() {
            if (choices != null && !choices.isEmpty()) {
                Choice choice = choices.get(0);
                if (choice.message() != null) {
                    return choice.message().content();
                }
            }
            return null;
        }
    }

    record Choice(
        Integer index,
        Message message,
        String finishReason
    ) {}

    record Message(
        String role,
        String content
    ) {}

    record Usage(
        Integer promptTokens,
        Integer completionTokens,
        Integer totalTokens
    ) {}
}
