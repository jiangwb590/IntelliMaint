package com.llmops.conversation.controller;

import com.llmops.common.result.PageResult;
import com.llmops.common.result.Result;
import com.llmops.conversation.dto.*;
import com.llmops.conversation.service.MessageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * 消息控制器
 */
@RestController
@RequestMapping("/messages")
@RequiredArgsConstructor
public class MessageController {

    private final MessageService messageService;

    /**
     * 发送消息
     */
    @PostMapping
    public Result<MessageDTO> sendMessage(
            @Valid @RequestBody SendMessageRequest request,
            @RequestHeader("X-User-Id") String userId) {
        return Result.success(messageService.sendMessage(request, UUID.fromString(userId)));
    }

    /**
     * 获取消息历史
     */
    @GetMapping("/conversation/{conversationId}")
    public Result<PageResult<MessageDTO>> getMessageHistory(
            @PathVariable UUID conversationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @RequestHeader("X-User-Id") String userId) {
        return Result.success(messageService.getMessageHistory(
                conversationId, UUID.fromString(userId), page, size));
    }

    /**
     * 消息反馈
     */
    @PostMapping("/feedback")
    public Result<Void> updateFeedback(
            @Valid @RequestBody MessageFeedbackRequest request,
            @RequestHeader("X-User-Id") String userId) {
        messageService.updateFeedback(request, UUID.fromString(userId));
        return Result.success();
    }

    /**
     * 重新生成回答
     */
    @PostMapping("/{messageId}/regenerate")
    public Result<MessageDTO> regenerateMessage(
            @PathVariable UUID messageId,
            @RequestHeader("X-User-Id") String userId) {
        return Result.success(messageService.regenerateMessage(messageId, UUID.fromString(userId)));
    }
}
