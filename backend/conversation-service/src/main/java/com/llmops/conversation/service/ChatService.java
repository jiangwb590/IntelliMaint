package com.llmops.conversation.service;

import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.Result;
import com.llmops.conversation.client.AIServiceClient;
import com.llmops.conversation.client.KnowledgeServiceClient;
import com.llmops.conversation.client.PromptServiceClient;
import com.llmops.conversation.dto.DebugChatRequest;
import com.llmops.conversation.dto.DebugChatResponse;
import com.llmops.conversation.entity.Conversation;
import com.llmops.conversation.entity.Message;
import com.llmops.conversation.repository.ConversationRepository;
import com.llmops.conversation.repository.MessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 聊天服务
 * 提供统一的对话接口，整合会话管理、消息存储和长期记忆
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatService {

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final AIServiceClient aiServiceClient;
    private final LongTermMemoryService longTermMemoryService;
    private final PromptServiceClient promptServiceClient;
    private final KnowledgeServiceClient knowledgeServiceClient;

    /**
     * 调试对话（非流式）
     */
    @Transactional
    public DebugChatResponse debugChat(DebugChatRequest request, UUID userId, UUID workspaceId) {
        log.info("开始调试对话: appId={}, userId={}, content={}", 
                request.getAppId(), userId, 
                request.getContent() != null ? request.getContent().substring(0, Math.min(50, request.getContent().length())) : "null");
        
        // 获取或创建会话
        Conversation conversation = getOrCreateConversation(request, userId, workspaceId);
        log.info("会话信息: conversationId={}", conversation.getId());

        // 保存用户消息
        Message userMessage = saveUserMessage(conversation.getId(), request.getContent());
        log.info("用户消息已保存: messageId={}", userMessage.getId());

        // 构建上下文
        List<AIServiceClient.ChatRequest.Message> context = buildContext(conversation.getId(), request);
        log.info("构建上下文完成: contextSize={}", context.size());

        // 调用AI服务
        String model = request.getModel() != null ? request.getModel() : "qwen-max";
        double temperature = request.getTemperature() != null ? request.getTemperature() : 0.7;
        int maxTokens = request.getMaxTokens() != null ? request.getMaxTokens() : 2048;

        AIServiceClient.ChatRequest chatRequest = new AIServiceClient.ChatRequest(
                model,
                context,
                temperature,
                maxTokens,
                false
        );

        // 先调用 AI 服务，获取响应后再创建消息（避免 content 为 null）
        Message assistantMessage = new Message();
        assistantMessage.setConversationId(conversation.getId());
        assistantMessage.setParentMessageId(userMessage.getId());
        assistantMessage.setRole(Message.MessageRole.ASSISTANT);
        assistantMessage.setModelName(model);

        try {
            log.info("调用 AI 服务: model={}, workspaceId={}", model, workspaceId);
            // 使用工作空间感知的 AI 服务调用
            var response = aiServiceClient.chatWithWorkspace(workspaceId, chatRequest);
            log.info("AI 服务响应: success={}, code={}, message={}", 
                    response.isSuccess(), response.getCode(), response.getMessage());

            if (response.isSuccess() && response.getData() != null) {
                AIServiceClient.ChatResponse chatResponse = response.getData();
                String content = chatResponse.content();
                log.info("AI 响应内容长度: {}, id={}", 
                        content != null ? content.length() : "null",
                        chatResponse.id());
                // 确保 content 不为 null
                assistantMessage.setContent(content != null ? content : "");
                assistantMessage.setInputTokens(chatResponse.inputTokens());
                assistantMessage.setOutputTokens(chatResponse.outputTokens());
                assistantMessage.setStatus(Message.MessageStatus.COMPLETED);
                log.info("AI 消息准备完成: contentLength={}", assistantMessage.getContent().length());
            } else {
                log.error("AI服务调用失败: code={}, message={}", response.getCode(), response.getMessage());
                assistantMessage.setContent("");
                assistantMessage.setStatus(Message.MessageStatus.FAILED);
                assistantMessage.setErrorMessage("AI服务调用失败: " +
                        (response.getMessage() != null ? response.getMessage() : "未知错误"));
            }
        } catch (Exception e) {
            log.error("AI调用异常", e);
            assistantMessage.setContent("");
            assistantMessage.setStatus(Message.MessageStatus.FAILED);
            assistantMessage.setErrorMessage("AI服务异常: " + e.getMessage());
        }

        // 保存消息（此时 content 已有值）
        assistantMessage = messageRepository.save(assistantMessage);
        log.info("AI 消息已保存: messageId={}, status={}", assistantMessage.getId(), assistantMessage.getStatus());

        // 更新会话统计
        updateConversationStats(conversation.getId(), assistantMessage);

        // 触发长期记忆检查（如果启用）
        boolean memoryGenerated = false;
        if (Boolean.TRUE.equals(request.getEnableLongTermMemory())) {
            try {
                longTermMemoryService.checkAndGenerateSummary(
                        conversation.getAppId(), conversation.getId(), conversation.getWorkspaceId());
                memoryGenerated = true;
            } catch (Exception e) {
                log.warn("长期记忆检查失败: {}", e.getMessage());
            }
        }

        DebugChatResponse result = DebugChatResponse.builder()
                .conversationId(conversation.getId())
                .userMessageId(userMessage.getId())
                .assistantMessageId(assistantMessage.getId())
                .content(assistantMessage.getContent())
                .model(model)
                .inputTokens(assistantMessage.getInputTokens())
                .outputTokens(assistantMessage.getOutputTokens())
                .memoryGenerated(memoryGenerated)
                .build();
        
        log.info("调试对话完成: contentLength={}", result.getContent() != null ? result.getContent().length() : 0);
        return result;
    }

    /**
     * 获取或创建会话
     */
    private Conversation getOrCreateConversation(DebugChatRequest request, UUID userId, UUID workspaceId) {
        if (request.getConversationId() != null) {
            Conversation conversation = conversationRepository.findById(request.getConversationId())
                    .orElseThrow(() -> new BusinessException("会话不存在"));
            if (!conversation.getUserId().equals(userId)) {
                throw new BusinessException("无权访问此会话");
            }
            return conversation;
        }

        // 创建新会话
        Conversation conversation = new Conversation();
        conversation.setUserId(userId);
        conversation.setWorkspaceId(workspaceId != null ? workspaceId : UUID.randomUUID());
        conversation.setAppId(request.getAppId());
        conversation.setModelName(request.getModel());
        conversation.setTitle("调试对话");
        conversation.setMessageCount(0);
        conversation.setTokenUsage(0L);
        conversation.setIsPinned(false);
        conversation.setCreatedAt(LocalDateTime.now());
        conversation.setUpdatedAt(LocalDateTime.now());
        return conversationRepository.save(conversation);
    }

    /**
     * 保存用户消息
     */
    private Message saveUserMessage(UUID conversationId, String content) {
        Message message = new Message();
        message.setConversationId(conversationId);
        message.setRole(Message.MessageRole.USER);
        message.setContent(content);
        message.setStatus(Message.MessageStatus.COMPLETED);
        message.setCreatedAt(LocalDateTime.now());
        return messageRepository.save(message);
    }

    /**
     * 构建对话上下文
     */
    private List<AIServiceClient.ChatRequest.Message> buildContext(UUID conversationId, DebugChatRequest request) {
        List<AIServiceClient.ChatRequest.Message> context = new ArrayList<>();

        // 获取系统提示词（优先级：请求参数 > 应用关联的 Prompt 模板 > 无）
        String systemPrompt = request.getSystemPrompt();

        // 如果没有传入系统提示词，尝试从应用关联的 Prompt 模板获取
        if ((systemPrompt == null || systemPrompt.isEmpty()) && request.getAppId() != null) {
            systemPrompt = getPromptFromApp(request.getAppId(), request.getContent());
        }

        // 知识库检索增强（RAG）
        if (request.getKnowledgeBaseIds() != null && !request.getKnowledgeBaseIds().isEmpty()) {
            String knowledgeContext = retrieveKnowledge(request.getKnowledgeBaseIds(), request.getContent());
            if (knowledgeContext != null && !knowledgeContext.isEmpty()) {
                if (systemPrompt != null && !systemPrompt.isEmpty()) {
                    systemPrompt = systemPrompt + "\n\n" + knowledgeContext + "\n请优先使用上述知识库信息回答用户问题，如果知识库中没有相关信息，请明确告知用户。";
                } else {
                    systemPrompt = knowledgeContext + "\n请优先使用上述知识库信息回答用户问题，如果知识库中没有相关信息，请明确告知用户。";
                }
            }
        }

        // 添加系统提示词
        if (systemPrompt != null && !systemPrompt.isEmpty()) {
            context.add(new AIServiceClient.ChatRequest.Message("system", systemPrompt));
        }

        // 如果有传入历史消息，使用历史消息
        if (request.getHistory() != null && !request.getHistory().isEmpty()) {
            for (DebugChatRequest.MessageItem item : request.getHistory()) {
                context.add(new AIServiceClient.ChatRequest.Message(item.getRole(), item.getContent()));
            }
        } else {
            // 否则从数据库加载历史消息
            List<Message> history = messageRepository
                    .findTop20ByConversationIdAndRoleInOrderByCreatedAtDesc(
                            conversationId,
                            List.of(Message.MessageRole.USER, Message.MessageRole.ASSISTANT)
                    );

            // 反转顺序（从早到晚）
            for (int i = history.size() - 1; i >= 0; i--) {
                Message msg = history.get(i);
                context.add(new AIServiceClient.ChatRequest.Message(
                        msg.getRole().name().toLowerCase(),
                        msg.getContent()
                ));
            }
        }

        // 添加当前用户消息
        context.add(new AIServiceClient.ChatRequest.Message("user", request.getContent()));

        return context;
    }

    /**
     * 更新会话统计
     */
    private void updateConversationStats(UUID conversationId, Message assistantMessage) {
        conversationRepository.updateLastMessageTime(conversationId);
        long tokens = (assistantMessage.getInputTokens() != null ? assistantMessage.getInputTokens() : 0) +
                (assistantMessage.getOutputTokens() != null ? assistantMessage.getOutputTokens() : 0);
        conversationRepository.addTokenUsage(conversationId, tokens);
    }

    /**
     * 从应用配置中获取渲染后的 Prompt（app-service 已移除，返回 null）
     */
    private String getPromptFromApp(UUID appId, String userInput) {
        return null;
    }

    /**
     * 从知识库检索相关内容
     */
    private String retrieveKnowledge(List<UUID> knowledgeBaseIds, String query) {
        try {
            List<String> ids = knowledgeBaseIds.stream()
                    .map(UUID::toString)
                    .collect(Collectors.toList());

            log.info("知识库检索: knowledgeBaseIds={}, query={}", ids, query);

            Result<List<KnowledgeServiceClient.SearchResult>> result =
                    knowledgeServiceClient.batchSearch(ids, query, 5);

            if (result == null) {
                log.warn("知识库检索返回null: knowledgeBaseIds={}, query={}", ids, query);
                return null;
            }
            if (!result.isSuccess()) {
                log.warn("知识库检索失败: knowledgeBaseIds={}, code={}, message={}", ids, result.getCode(), result.getMessage());
                return null;
            }
            if (result.getData() == null || result.getData().isEmpty()) {
                log.warn("知识库检索无结果: knowledgeBaseIds={}, query={}", ids, query);
                return null;
            }

            List<KnowledgeServiceClient.SearchResult> searchResults = result.getData();
            log.info("知识库检索成功: 找到 {} 条相关内容", searchResults.size());

            // 构建知识库上下文
            StringBuilder context = new StringBuilder();
            context.append("以下是从知识库中检索到的相关信息，请基于这些信息回答用户问题：\n\n");

            for (int i = 0; i < searchResults.size(); i++) {
                KnowledgeServiceClient.SearchResult sr = searchResults.get(i);
                context.append("【参考文档").append(i + 1);
                if (sr.documentName() != null) {
                    context.append(" - ").append(sr.documentName());
                }
                context.append("】\n");
                context.append(sr.content()).append("\n\n");
            }

            return context.toString();

        } catch (Exception e) {
            log.error("知识库检索失败: {}", e.getMessage(), e);
            return null;
        }
    }
}
