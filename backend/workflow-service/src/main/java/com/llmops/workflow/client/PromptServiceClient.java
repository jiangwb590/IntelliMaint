package com.llmops.workflow.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

/**
 * Prompt 服务 Feign 客户端
 */
@FeignClient(name = "ai-service", contextId = "workflowPromptClient")
public interface PromptServiceClient {

    /**
     * 渲染 Prompt
     */
    @PostMapping("/api/internal/prompts/render")
    PromptRenderResponse renderPrompt(@RequestBody PromptRenderRequest request);

    /**
     * Prompt 渲染请求
     */
    record PromptRenderRequest(
            UUID templateId,
            String version,
            Map<String, Object> variables,
            Boolean includeSystemPrompt
    ) {}

    /**
     * Prompt 渲染响应
     */
    record PromptRenderResponse(
            String renderedContent,
            String systemPrompt,
            String version,
            Map<String, Object> usedVariables
    ) {}
}
