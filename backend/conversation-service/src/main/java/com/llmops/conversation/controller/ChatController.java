package com.llmops.conversation.controller;

import com.llmops.common.result.Result;
import com.llmops.conversation.dto.DebugChatRequest;
import com.llmops.conversation.dto.DebugChatResponse;
import com.llmops.conversation.dto.SuggestedQuestionsRequest;
import com.llmops.conversation.dto.SuggestedQuestionsResponse;
import com.llmops.conversation.service.ChatService;
import com.llmops.conversation.service.StreamingChatService;
import com.llmops.conversation.service.SuggestionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.UUID;

/**
 * 聊天控制器
 * 提供统一的对话接口，支持长期记忆等功能
 */
@RestController
@RequestMapping("/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;
    private final StreamingChatService streamingChatService;
    private final SuggestionService suggestionService;

    /**
     * 调试对话接口（非流式）
     */
    @PostMapping("/debug")
    public Result<DebugChatResponse> debugChat(
            @RequestBody DebugChatRequest request,
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-Workspace-Id", required = false) String workspaceId) {
        UUID userUuid = UUID.fromString(userId);
        UUID workspaceUuid = workspaceId != null ? UUID.fromString(workspaceId) : null;
        return Result.success(chatService.debugChat(request, userUuid, workspaceUuid));
    }

    /**
     * 调试对话接口（流式 SSE）
     */
    @PostMapping(value = "/debug/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> debugChatStream(
            @RequestBody DebugChatRequest request,
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-Workspace-Id", required = false) String workspaceId) {
        UUID userUuid = UUID.fromString(userId);
        UUID workspaceUuid = workspaceId != null ? UUID.fromString(workspaceId) : null;
        return streamingChatService.debugChatStream(request, userUuid, workspaceUuid);
    }

    /**
     * 生成建议问题
     * 根据对话历史生成 3 条用户可能的后续问题
     */
    @PostMapping("/suggestions")
    public Result<SuggestedQuestionsResponse> generateSuggestions(
            @RequestBody SuggestedQuestionsRequest request,
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-Workspace-Id", required = false) String workspaceId) {
        UUID workspaceUuid = workspaceId != null ? UUID.fromString(workspaceId) : null;
        return Result.success(suggestionService.generateSuggestions(request, workspaceUuid));
    }
}