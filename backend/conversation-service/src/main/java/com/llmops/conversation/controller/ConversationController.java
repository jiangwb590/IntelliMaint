package com.llmops.conversation.controller;

import com.llmops.common.result.PageResult;
import com.llmops.common.result.Result;
import com.llmops.conversation.dto.ConversationDTO;
import com.llmops.conversation.dto.CreateConversationRequest;
import com.llmops.conversation.service.ConversationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * 会话控制器
 */
@RestController
@RequestMapping("/conversations")
@RequiredArgsConstructor
public class ConversationController {

    private final ConversationService conversationService;

    /**
     * 创建会话
     */
    @PostMapping
    public Result<ConversationDTO> createConversation(
            @Valid @RequestBody CreateConversationRequest request,
            @RequestHeader("X-User-Id") String userId) {
        return Result.success(conversationService.createConversation(request, UUID.fromString(userId)));
    }

    /**
     * 获取会话详情
     */
    @GetMapping("/{id}")
    public Result<ConversationDTO> getConversation(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") String userId) {
        return Result.success(conversationService.getConversation(id, UUID.fromString(userId)));
    }

    /**
     * 删除会话
     */
    @DeleteMapping("/{id}")
    public Result<Void> deleteConversation(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") String userId) {
        conversationService.deleteConversation(id, UUID.fromString(userId));
        return Result.success();
    }

    /**
     * 获取会话列表
     */
    @GetMapping
    public Result<PageResult<ConversationDTO>> listConversations(
            @RequestParam UUID appId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestHeader("X-User-Id") String userId) {
        return Result.success(conversationService.listConversations(
                UUID.fromString(userId), appId, page, size));
    }

    /**
     * 置顶/取消置顶会话
     */
    @PostMapping("/{id}/pin")
    public Result<Void> togglePin(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") String userId) {
        conversationService.togglePin(id, UUID.fromString(userId));
        return Result.success();
    }

    /**
     * 更新会话标题
     */
    @PutMapping("/{id}/title")
    public Result<Void> updateTitle(
            @PathVariable UUID id,
            @RequestBody String title,
            @RequestHeader("X-User-Id") String userId) {
        conversationService.updateTitle(id, UUID.fromString(userId), title);
        return Result.success();
    }
}
