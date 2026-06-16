package com.llmops.workflow.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 执行状态WebSocket处理器
 */
@Slf4j
@Component
public class ExecutionWebSocketHandler extends TextWebSocketHandler {

    private final ObjectMapper objectMapper = new ObjectMapper();

    // 执行ID -> WebSocket会话
    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();

    // 会话ID -> 执行ID
    private final Map<String, String> sessionToExecution = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String executionId = getExecutionIdFromSession(session);
        if (executionId != null) {
            sessions.put(executionId, session);
            sessionToExecution.put(session.getId(), executionId);
            log.debug("WebSocket连接建立: executionId={}, sessionId={}", executionId, session.getId());
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        String sessionId = session.getId();
        String executionId = sessionToExecution.remove(sessionId);
        if (executionId != null) {
            sessions.remove(executionId);
            log.debug("WebSocket连接关闭: executionId={}, sessionId={}", executionId, sessionId);
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        // 处理客户端消息（如心跳、取消执行等）
        String payload = message.getPayload();
        log.debug("收到WebSocket消息: {}", payload);

        // 可以解析消息并执行相应操作
        // 例如: 客户端发送 {"action": "cancel"} 取消执行
    }

    /**
     * 发送执行状态更新
     */
    public void sendExecutionUpdate(String executionId, String status, Object data) {
        WebSocketSession session = sessions.get(executionId);
        if (session != null && session.isOpen()) {
            try {
                Map<String, Object> message = Map.of(
                    "type", "execution_update",
                    "executionId", executionId,
                    "status", status,
                    "data", data,
                    "timestamp", System.currentTimeMillis()
                );
                session.sendMessage(new TextMessage(objectMapper.writeValueAsString(message)));
            } catch (IOException e) {
                log.error("发送执行状态更新失败: executionId={}", executionId, e);
            }
        }
    }

    /**
     * 发送节点状态更新
     */
    public void sendNodeUpdate(String executionId, String nodeId, String status, Object output) {
        WebSocketSession session = sessions.get(executionId);
        if (session != null && session.isOpen()) {
            try {
                Map<String, Object> message = Map.of(
                    "type", "node_update",
                    "executionId", executionId,
                    "nodeId", nodeId,
                    "status", status,
                    "output", output,
                    "timestamp", System.currentTimeMillis()
                );
                session.sendMessage(new TextMessage(objectMapper.writeValueAsString(message)));
            } catch (IOException e) {
                log.error("发送节点状态更新失败: executionId={}, nodeId={}", executionId, nodeId, e);
            }
        }
    }

    /**
     * 发送执行日志
     */
    public void sendExecutionLog(String executionId, String nodeId, String level, String message) {
        WebSocketSession session = sessions.get(executionId);
        if (session != null && session.isOpen()) {
            try {
                Map<String, Object> logMessage = Map.of(
                    "type", "log",
                    "executionId", executionId,
                    "nodeId", nodeId,
                    "level", level,
                    "message", message,
                    "timestamp", System.currentTimeMillis()
                );
                session.sendMessage(new TextMessage(objectMapper.writeValueAsString(logMessage)));
            } catch (IOException e) {
                log.error("发送执行日志失败: executionId={}", executionId, e);
            }
        }
    }

    /**
     * 从会话URL中获取执行ID
     */
    private String getExecutionIdFromSession(WebSocketSession session) {
        String path = session.getUri().getPath();
        // URL格式: /ws/workflow/execution/{executionId}
        String[] parts = path.split("/");
        if (parts.length >= 5) {
            return parts[parts.length - 1];
        }
        return null;
    }
}
