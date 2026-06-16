package com.llmops.conversation.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.common.exception.BusinessException;
import com.llmops.conversation.client.AIServiceClient;
import com.llmops.conversation.dto.StreamMessageResponse;
import com.llmops.conversation.entity.Conversation;
import com.llmops.conversation.entity.Message;
import com.llmops.conversation.repository.ConversationRepository;
import com.llmops.conversation.repository.MessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 对话WebSocket处理器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ConversationWebSocketHandler extends TextWebSocketHandler {

    private final ObjectMapper objectMapper;
    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final AIServiceClient aiServiceClient;

    // 存储用户会话 sessionId -> userId
    private final Map<String, UUID> sessionUserMap = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        // 从URL参数获取用户ID和会话ID
        String query = session.getUri().getQuery();
        UUID userId = extractParam(query, "userId");
        UUID conversationId = extractParam(query, "conversationId");

        if (userId == null || conversationId == null) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }

        // 验证会话权限
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElse(null);
        if (conversation == null || !conversation.getUserId().equals(userId)) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        sessionUserMap.put(session.getId(), userId);
        session.getAttributes().put("conversationId", conversationId);
        session.getAttributes().put("userId", userId);

        log.info("WebSocket连接建立: session={}, userId={}, conversationId={}",
                session.getId(), userId, conversationId);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        String payload = message.getPayload();
        log.debug("收到消息: {}", payload);

        try {
            WebSocketMessage wsMessage = objectMapper.readValue(payload, WebSocketMessage.class);
            UUID userId = (UUID) session.getAttributes().get("userId");
            UUID conversationId = (UUID) session.getAttributes().get("conversationId");

            switch (wsMessage.getType()) {
                case "chat":
                    handleChatMessage(session, wsMessage, userId, conversationId);
                    break;
                case "stop":
                    handleStopGeneration(session, conversationId);
                    break;
                default:
                    sendError(session, "未知消息类型: " + wsMessage.getType());
            }
        } catch (Exception e) {
            log.error("处理消息失败", e);
            sendError(session, "消息处理失败: " + e.getMessage());
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        sessionUserMap.remove(session.getId());
        log.info("WebSocket连接关闭: session={}, status={}", session.getId(), status);
    }

    /**
     * 处理对话消息（流式）
     */
    private void handleChatMessage(WebSocketSession session, WebSocketMessage wsMessage,
                                   UUID userId, UUID conversationId) throws IOException {
        String content = wsMessage.getContent();
        if (content == null || content.trim().isEmpty()) {
            sendError(session, "消息内容不能为空");
            return;
        }

        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new BusinessException("会话不存在"));

        // 保存用户消息
        Message userMessage = new Message();
        userMessage.setConversationId(conversationId);
        userMessage.setRole(Message.MessageRole.USER);
        userMessage.setContent(content);
        userMessage.setStatus(Message.MessageStatus.COMPLETED);
        userMessage = messageRepository.save(userMessage);

        // 创建AI消息（占位）
        String modelName = conversation.getModelName() != null ?
                conversation.getModelName() : "qwen-turbo";

        Message assistantMessage = new Message();
        assistantMessage.setConversationId(conversationId);
        assistantMessage.setParentMessageId(userMessage.getId());
        assistantMessage.setRole(Message.MessageRole.ASSISTANT);
        assistantMessage.setModelName(modelName);
        assistantMessage.setStatus(Message.MessageStatus.PROCESSING);
        assistantMessage = messageRepository.save(assistantMessage);

        // 发送开始事件
        sendEvent(session, StreamMessageResponse.builder()
                .event(StreamMessageResponse.EventType.START)
                .messageId(assistantMessage.getId())
                .timestamp(System.currentTimeMillis())
                .build());

        // 获取历史上下文
        List<AIServiceClient.ChatRequest.Message> context = buildContext(conversationId);
        context.add(new AIServiceClient.ChatRequest.Message("user", content));

        // 模拟流式生成（实际应该调用AI服务的流式接口）
        // 这里使用非流式接口模拟
        try {
            AIServiceClient.ChatRequest request = new AIServiceClient.ChatRequest(
                    modelName,
                    context,
                    0.7,
                    2048,
                    false
            );

            // 使用工作空间级别的API
            var response = aiServiceClient.chatWithWorkspace(conversation.getWorkspaceId(), request);

            if (response.isSuccess() && response.getData() != null) {
                String responseContent = response.getData().content();

                // 模拟流式输出，分块发送
                int chunkSize = 10;
                StringBuilder accumulated = new StringBuilder();
                for (int i = 0; i < responseContent.length(); i += chunkSize) {
                    String chunk = responseContent.substring(i, Math.min(i + chunkSize, responseContent.length()));
                    accumulated.append(chunk);

                    sendEvent(session, StreamMessageResponse.builder()
                            .event(StreamMessageResponse.EventType.CONTENT)
                            .messageId(assistantMessage.getId())
                            .content(chunk)
                            .timestamp(System.currentTimeMillis())
                            .build());

                    // 模拟延迟
                    try {
                        Thread.sleep(50);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }

                // 更新消息为完成状态
                assistantMessage.setContent(accumulated.toString());
                assistantMessage.setStatus(Message.MessageStatus.COMPLETED);
                assistantMessage.setOutputTokens(response.getData().outputTokens());
                assistantMessage.setInputTokens(response.getData().inputTokens());
                messageRepository.save(assistantMessage);

                // 更新会话统计
                conversationRepository.updateLastMessageTime(conversationId);
                long tokens = (assistantMessage.getInputTokens() != null ? assistantMessage.getInputTokens() : 0) +
                        (assistantMessage.getOutputTokens() != null ? assistantMessage.getOutputTokens() : 0);
                conversationRepository.addTokenUsage(conversationId, tokens);

                // 发送结束事件
                sendEvent(session, StreamMessageResponse.builder()
                        .event(StreamMessageResponse.EventType.END)
                        .messageId(assistantMessage.getId())
                        .modelName(modelName)
                        .inputTokens(assistantMessage.getInputTokens())
                        .outputTokens(assistantMessage.getOutputTokens())
                        .timestamp(System.currentTimeMillis())
                        .build());

            } else {
                throw new RuntimeException("AI服务调用失败");
            }

        } catch (Exception e) {
            log.error("AI生成失败", e);

            assistantMessage.setStatus(Message.MessageStatus.FAILED);
            assistantMessage.setErrorMessage(e.getMessage());
            messageRepository.save(assistantMessage);

            sendEvent(session, StreamMessageResponse.builder()
                    .event(StreamMessageResponse.EventType.ERROR)
                    .messageId(assistantMessage.getId())
                    .errorMessage(e.getMessage())
                    .timestamp(System.currentTimeMillis())
                    .build());
        }
    }

    private void handleStopGeneration(WebSocketSession session, UUID conversationId) {
        // 实现停止生成逻辑
        log.info("用户请求停止生成: conversationId={}", conversationId);
    }

    private void sendEvent(WebSocketSession session, StreamMessageResponse event) throws IOException {
        if (session.isOpen()) {
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(event)));
        }
    }

    private void sendError(WebSocketSession session, String error) throws IOException {
        sendEvent(session, StreamMessageResponse.builder()
                .event(StreamMessageResponse.EventType.ERROR)
                .errorMessage(error)
                .timestamp(System.currentTimeMillis())
                .build());
    }

    private List<AIServiceClient.ChatRequest.Message> buildContext(UUID conversationId) {
        List<Message> history = messageRepository
                .findTop20ByConversationIdAndRoleInOrderByCreatedAtDesc(
                        conversationId,
                        List.of(Message.MessageRole.USER, Message.MessageRole.ASSISTANT)
                );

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

    private UUID extractParam(String query, String paramName) {
        if (query == null) return null;
        for (String param : query.split("&")) {
            String[] pair = param.split("=");
            if (pair.length == 2 && pair[0].equals(paramName)) {
                try {
                    return UUID.fromString(pair[1]);
                } catch (IllegalArgumentException e) {
                    return null;
                }
            }
        }
        return null;
    }

    // WebSocket消息结构
    private record WebSocketMessage(String type, String content, UUID parentMessageId) {
        public String getType() { return type; }
        public String getContent() { return content; }
        public UUID getParentMessageId() { return parentMessageId; }
    }
}
