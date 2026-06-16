package com.llmops.conversation.service;

import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.PageResult;
import com.llmops.conversation.client.AIServiceClient;
import com.llmops.conversation.dto.*;
import com.llmops.conversation.entity.Conversation;
import com.llmops.conversation.entity.Message;
import com.llmops.conversation.repository.ConversationRepository;
import com.llmops.conversation.repository.MessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * 消息服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MessageService {

    private final MessageRepository messageRepository;
    private final ConversationRepository conversationRepository;
    private final AIServiceClient aiServiceClient;
    private final LongTermMemoryService longTermMemoryService;

    /**
     * 发送消息（非流式）
     */
    @Transactional
    public MessageDTO sendMessage(SendMessageRequest request, UUID userId) {
        UUID conversationId = request.getConversationId();

        // 验证会话存在且属于用户
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new BusinessException("会话不存在"));
        if (!conversation.getUserId().equals(userId)) {
            throw new BusinessException("无权访问此会话");
        }

        // 保存用户消息
        Message userMessage = new Message();
        userMessage.setConversationId(conversationId);
        userMessage.setParentMessageId(request.getParentMessageId());
        userMessage.setRole(Message.MessageRole.USER);
        userMessage.setContent(request.getContent());
        userMessage.setExtraInfo(request.getExtraInfo());
        userMessage.setStatus(Message.MessageStatus.COMPLETED);
        userMessage = messageRepository.save(userMessage);

        // 获取历史消息作为上下文
        List<AIServiceClient.ChatRequest.Message> context = buildContext(conversationId);
        context.add(new AIServiceClient.ChatRequest.Message("user", request.getContent()));

        // 调用AI服务
        String modelName = conversation.getModelName() != null ?
                conversation.getModelName() : "qwen-turbo";

        Message assistantMessage = new Message();
        assistantMessage.setConversationId(conversationId);
        assistantMessage.setParentMessageId(userMessage.getId());
        assistantMessage.setRole(Message.MessageRole.ASSISTANT);
        assistantMessage.setModelName(modelName);
        assistantMessage.setStatus(Message.MessageStatus.PROCESSING);
        assistantMessage = messageRepository.save(assistantMessage);

        try {
            AIServiceClient.ChatRequest chatRequest = new AIServiceClient.ChatRequest(
                    modelName,
                    context,
                    0.7,
                    2048,
                    false
            );

            // 使用工作空间感知的 AI 服务调用
            var response = aiServiceClient.chatWithWorkspace(conversation.getWorkspaceId(), chatRequest);

            if (response.isSuccess() && response.getData() != null) {
                AIServiceClient.ChatResponse chatResponse = response.getData();
                assistantMessage.setContent(chatResponse.content());
                assistantMessage.setInputTokens(chatResponse.inputTokens());
                assistantMessage.setOutputTokens(chatResponse.outputTokens());
                assistantMessage.setStatus(Message.MessageStatus.COMPLETED);
            } else {
                assistantMessage.setStatus(Message.MessageStatus.FAILED);
                assistantMessage.setErrorMessage("AI服务调用失败: " +
                        (response.getMessage() != null ? response.getMessage() : "未知错误"));
            }
        } catch (Exception e) {
            log.error("AI调用失败", e);
            assistantMessage.setStatus(Message.MessageStatus.FAILED);
            assistantMessage.setErrorMessage("AI服务异常: " + e.getMessage());
        }

        assistantMessage = messageRepository.save(assistantMessage);

        // 更新会话统计
        conversationRepository.updateLastMessageTime(conversationId);
        long tokens = (assistantMessage.getInputTokens() != null ? assistantMessage.getInputTokens() : 0) +
                (assistantMessage.getOutputTokens() != null ? assistantMessage.getOutputTokens() : 0);
        conversationRepository.addTokenUsage(conversationId, tokens);

        // 异步检查并生成长期记忆
        try {
            longTermMemoryService.checkAndGenerateSummary(
                    conversation.getAppId(), conversationId, conversation.getWorkspaceId());
        } catch (Exception e) {
            log.warn("长期记忆生成检查失败: {}", e.getMessage());
        }

        return convertToDTO(assistantMessage);
    }

    /**
     * 获取消息历史
     */
    public PageResult<MessageDTO> getMessageHistory(UUID conversationId, UUID userId, int page, int size) {
        // 验证权限
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new BusinessException("会话不存在"));
        if (!conversation.getUserId().equals(userId)) {
            throw new BusinessException("无权访问此会话");
        }

        Pageable pageable = PageRequest.of(page, size);
        Page<Message> messages = messageRepository.findByConversationIdOrderByCreatedAtAsc(conversationId, pageable);

        List<MessageDTO> dtos = messages.getContent().stream()
                .map(this::convertToDTO)
                .toList();

        return PageResult.of(page, size, messages.getTotalElements(), dtos);
    }

    /**
     * 更新消息反馈
     */
    @Transactional
    public void updateFeedback(MessageFeedbackRequest request, UUID userId) {
        Message message = messageRepository.findById(request.getMessageId())
                .orElseThrow(() -> new BusinessException("消息不存在"));

        // 验证会话归属
        Conversation conversation = conversationRepository.findById(message.getConversationId())
                .orElseThrow(() -> new BusinessException("会话不存在"));
        if (!conversation.getUserId().equals(userId)) {
            throw new BusinessException("无权操作此消息");
        }

        messageRepository.updateFeedback(
                request.getMessageId(),
                request.getFeedback(),
                request.getReason()
        );
    }

    /**
     * 重新生成回答
     */
    @Transactional
    public MessageDTO regenerateMessage(UUID messageId, UUID userId) {
        Message assistantMessage = messageRepository.findById(messageId)
                .orElseThrow(() -> new BusinessException("消息不存在"));

        if (assistantMessage.getRole() != Message.MessageRole.ASSISTANT) {
            throw new BusinessException("只能重新生成AI回复");
        }

        Conversation conversation = conversationRepository.findById(assistantMessage.getConversationId())
                .orElseThrow(() -> new BusinessException("会话不存在"));
        if (!conversation.getUserId().equals(userId)) {
            throw new BusinessException("无权操作此会话");
        }

        // 找到对应的用户消息
        Message userMessage = messageRepository.findById(assistantMessage.getParentMessageId())
                .orElseThrow(() -> new BusinessException("父消息不存在"));

        // 删除当前AI消息并重新生成
        messageRepository.delete(assistantMessage);

        SendMessageRequest request = new SendMessageRequest();
        request.setConversationId(conversation.getId());
        request.setContent(userMessage.getContent());
        request.setParentMessageId(userMessage.getParentMessageId());

        return sendMessage(request, userId);
    }

    /**
     * 构建对话上下文
     */
    private List<AIServiceClient.ChatRequest.Message> buildContext(UUID conversationId) {
        List<Message> history = messageRepository
                .findTop20ByConversationIdAndRoleInOrderByCreatedAtDesc(
                        conversationId,
                        List.of(Message.MessageRole.USER, Message.MessageRole.ASSISTANT)
                );

        // 反转顺序（从早到晚）
        List<AIServiceClient.ChatRequest.Message> context = new ArrayList<>();
        for (int i = history.size() - 1; i >= 0; i--) {
            Message msg = history.get(i);
            context.add(new AIServiceClient.ChatRequest.Message(
                    msg.getRole().name().toLowerCase(),
                    msg.getContent()
            ));
        }
        return context;
    }

    /**
     * 转换为DTO
     */
    private MessageDTO convertToDTO(Message message) {
        MessageDTO dto = new MessageDTO();
        dto.setId(message.getId());
        dto.setConversationId(message.getConversationId());
        dto.setParentMessageId(message.getParentMessageId());
        dto.setRole(message.getRole());
        dto.setContent(message.getContent());
        dto.setExtraInfo(message.getExtraInfo());
        dto.setModelName(message.getModelName());
        dto.setInputTokens(message.getInputTokens());
        dto.setOutputTokens(message.getOutputTokens());
        dto.setStatus(message.getStatus());
        dto.setErrorMessage(message.getErrorMessage());
        dto.setFeedback(message.getFeedback());
        dto.setFeedbackReason(message.getFeedbackReason());
        dto.setCreatedAt(message.getCreatedAt());
        return dto;
    }
}
