package com.llmops.ai.controller;

import com.llmops.ai.dto.*;
import com.llmops.ai.service.DynamicLLMService;
import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.Result;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.UUID;

/**
 * AI模型控制器
 * 所有 API 都需要工作空间配置 LLM 提供商
 */
@Slf4j
@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
public class AIModelController {

    private final DynamicLLMService dynamicLLMService;

    /**
     * 同步对话
     */
    @PostMapping("/chat")
    public Result<ChatResponse> chat(
            @RequestHeader(value = "X-Workspace-Id", required = false) String workspaceIdStr,
            @RequestBody ChatRequest request) {
        
        if (workspaceIdStr == null || workspaceIdStr.isEmpty()) {
            throw new BusinessException("请在工作空间中配置 LLM 提供商（设置 → 模型配置）");
        }
        
        UUID workspaceId = UUID.fromString(workspaceIdStr);
        ChatResponse response = dynamicLLMService.chat(workspaceId, request);
        return Result.success(response);
    }

    /**
     * 流式对话 (SSE)
     */
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chatStream(
            @RequestHeader(value = "X-Workspace-Id", required = false) String workspaceIdStr,
            @RequestBody ChatRequest request) {
        
        log.info("收到流式对话请求: model={}, messages={}", request.getModel(), 
                request.getMessages() != null ? request.getMessages().size() : 0);
        
        if (workspaceIdStr == null || workspaceIdStr.isEmpty()) {
            return Flux.just("[ERROR] 请在工作空间中配置 LLM 提供商（设置 → 模型配置）");
        }
        
        UUID workspaceId = UUID.fromString(workspaceIdStr);
        return dynamicLLMService.chatStream(workspaceId, request)
                .doOnNext(chunk -> log.debug("流式响应: {}", chunk))
                .doOnError(error -> log.error("流式对话出错", error))
                .doOnComplete(() -> log.info("流式对话完成"));
    }

    /**
     * 文本向量化
     */
    @PostMapping("/embed")
    public Result<EmbeddingResponse> embed(
            @RequestHeader(value = "X-Workspace-Id", required = false) String workspaceIdStr,
            @RequestBody EmbeddingRequest request) {
        
        if (workspaceIdStr == null || workspaceIdStr.isEmpty()) {
            throw new BusinessException("请在工作空间中配置 LLM 提供商（设置 → 模型配置）");
        }
        
        UUID workspaceId = UUID.fromString(workspaceIdStr);
        EmbeddingResponse response = dynamicLLMService.embed(workspaceId, request);
        return Result.success(response);
    }

    // ============ 内部 API（显式工作空间）============

    /**
     * 工作空间同步对话（内部调用）
     */
    @PostMapping("/internal/chat")
    public Result<ChatResponse> chatWithWorkspace(
            @RequestHeader(value = "X-Workspace-Id", required = false) String workspaceIdStr,
            @RequestBody ChatRequest request) {
        log.debug("工作空间对话请求: workspaceId={}, model={}", workspaceIdStr, request.getModel());
        
        if (workspaceIdStr == null || workspaceIdStr.isEmpty()) {
            throw new BusinessException("缺少工作空间 ID，请先配置工作空间的 LLM 提供商");
        }
        
        UUID workspaceId = UUID.fromString(workspaceIdStr);
        ChatResponse response = dynamicLLMService.chat(workspaceId, request);
        return Result.success(response);
    }

    /**
     * 工作空间流式对话（内部调用）
     */
    @PostMapping(value = "/internal/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chatStreamWithWorkspace(
            @RequestHeader(value = "X-Workspace-Id", required = false) String workspaceIdStr,
            @RequestBody ChatRequest request) {
        log.debug("工作空间流式对话请求: workspaceId={}, model={}", workspaceIdStr, request.getModel());
        
        if (workspaceIdStr == null || workspaceIdStr.isEmpty()) {
            return Flux.error(new BusinessException("缺少工作空间 ID，请先配置工作空间的 LLM 提供商"));
        }
        
        UUID workspaceId = UUID.fromString(workspaceIdStr);
        return dynamicLLMService.chatStream(workspaceId, request)
                .doOnNext(chunk -> log.debug("流式响应: {}", chunk))
                .doOnError(error -> log.error("流式对话出错", error))
                .doOnComplete(() -> log.info("流式对话完成"));
    }

    /**
     * 工作空间文本向量化（内部调用）
     */
    @PostMapping("/internal/embed")
    public Result<EmbeddingResponse> embedWithWorkspace(
            @RequestHeader(value = "X-Workspace-Id", required = false) String workspaceIdStr,
            @RequestBody EmbeddingRequest request) {
        log.debug("工作空间向量化请求: workspaceId={}, model={}", workspaceIdStr, request.getModel());
        
        if (workspaceIdStr == null || workspaceIdStr.isEmpty()) {
            throw new BusinessException("缺少工作空间 ID，请先配置工作空间的 LLM 提供商");
        }
        
        UUID workspaceId = UUID.fromString(workspaceIdStr);
        EmbeddingResponse response = dynamicLLMService.embed(workspaceId, request);
        return Result.success(response);
    }
}
