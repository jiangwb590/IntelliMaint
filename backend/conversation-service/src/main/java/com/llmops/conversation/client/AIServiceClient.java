package com.llmops.conversation.client;

import com.llmops.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.List;
import java.util.UUID;

/**
 * AI服务Feign客户端
 */
@FeignClient(name = "ai-service")
public interface AIServiceClient {

    // ============ 系统级 API（向后兼容）============

    /**
     * 对话补全
     */
    @PostMapping("/ai/chat")
    Result<ChatResponse> chat(@RequestBody ChatRequest request);

    /**
     * 流式对话（通过WebSocket处理）
     */
    @PostMapping("/ai/chat/stream")
    Result<ChatResponse> chatStream(@RequestBody ChatRequest request);

    /**
     * 文本嵌入
     */
    @PostMapping("/ai/embeddings")
    Result<EmbeddingResponse> embeddings(@RequestBody EmbeddingRequest request);

    // ============ 工作空间级 API ============

    /**
     * 工作空间对话补全
     */
    @PostMapping("/ai/internal/chat")
    Result<ChatResponse> chatWithWorkspace(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @RequestBody ChatRequest request);

    /**
     * 工作空间流式对话
     */
    @PostMapping("/ai/internal/chat/stream")
    Result<ChatResponse> chatStreamWithWorkspace(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @RequestBody ChatRequest request);

    /**
     * 工作空间文本嵌入
     */
    @PostMapping("/ai/internal/embed")
    Result<EmbeddingResponse> embeddingsWithWorkspace(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @RequestBody EmbeddingRequest request);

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

    /**
     * 对话响应 - 匹配 OpenAI 风格格式
     */
    record ChatResponse(
        String id,
        String model,
        List<Choice> choices,
        Usage usage,
        Long created
    ) {
        /**
         * 获取响应内容（便捷方法）
         */
        public String content() {
            if (choices != null && !choices.isEmpty()) {
                Choice choice = choices.get(0);
                if (choice.message() != null) {
                    return choice.message().content();
                }
            }
            return null;
        }

        /**
         * 获取输入Token数（便捷方法）
         */
        public Integer inputTokens() {
            return usage != null ? usage.promptTokens() : null;
        }

        /**
         * 获取输出Token数（便捷方法）
         */
        public Integer outputTokens() {
            return usage != null ? usage.completionTokens() : null;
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

    record EmbeddingRequest(String model, List<String> texts) {}

    record EmbeddingResponse(
        List<float[]> embeddings,
        Integer tokenCount,
        String model
    ) {}
}
