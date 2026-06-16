package com.llmops.integration.websocket;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 实时推送WebSocket处理器
 * 用于推送告警、工单状态变更等消息
 */
@Slf4j
@Component
public class RealtimePushHandler extends TextWebSocketHandler {

    // workspaceId -> Set<WebSocketSession>
    private final Map<UUID, Set<WebSocketSession>> workspaceSessions = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        log.info("WebSocket连接建立: {}", session.getId());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        String payload = message.getPayload();
        log.debug("收到WebSocket消息: {}", payload);

        // 解析订阅请求（格式：{"action":"subscribe","workspaceId":"xxx"}）
        if (payload.contains("subscribe")) {
            try {
                String workspaceId = extractWorkspaceId(payload);
                if (workspaceId != null) {
                    UUID wsId = UUID.fromString(workspaceId);
                    workspaceSessions.computeIfAbsent(wsId, k -> ConcurrentHashMap.newKeySet()).add(session);
                    log.info("会话订阅工作空间: sessionId={}, workspaceId={}", session.getId(), workspaceId);
                    session.sendMessage(new TextMessage("{\"type\":\"subscribed\",\"workspaceId\":\"" + workspaceId + "\"}"));
                }
            } catch (Exception e) {
                log.error("处理订阅请求失败", e);
            }
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        log.info("WebSocket连接关闭: {}, status: {}", session.getId(), status);
        // 从所有工作空间中移除该会话
        workspaceSessions.forEach((wsId, sessions) -> sessions.remove(session));
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        log.error("WebSocket传输错误: sessionId={}", session.getId(), exception);
    }

    /**
     * 向指定工作空间推送消息
     */
    public void pushToWorkspace(UUID workspaceId, String message) {
        Set<WebSocketSession> sessions = workspaceSessions.get(workspaceId);
        if (sessions != null && !sessions.isEmpty()) {
            TextMessage textMessage = new TextMessage(message);
            sessions.removeIf(session -> {
                try {
                    if (session.isOpen()) {
                        session.sendMessage(textMessage);
                        return false;
                    }
                } catch (IOException e) {
                    log.error("推送消息失败: sessionId={}", session.getId(), e);
                }
                return true; // 移除已关闭的会话
            });
        }
    }

    /**
     * 推送告警消息
     */
    public void pushAlert(UUID workspaceId, String alertId, String type, String equipment, String message) {
        String json = String.format(
                "{\"type\":\"alert\",\"data\":{\"id\":\"%s\",\"alertType\":\"%s\",\"equipment\":\"%s\",\"message\":\"%s\",\"timestamp\":\"%s\"}}",
                alertId, type, equipment, message, java.time.Instant.now().toString()
        );
        pushToWorkspace(workspaceId, json);
    }

    /**
     * 推送工单状态变更
     */
    public void pushWorkOrderStatus(UUID workspaceId, String workOrderId, String status, String title) {
        String json = String.format(
                "{\"type\":\"workorder_status\",\"data\":{\"id\":\"%s\",\"status\":\"%s\",\"title\":\"%s\",\"timestamp\":\"%s\"}}",
                workOrderId, status, title, java.time.Instant.now().toString()
        );
        pushToWorkspace(workspaceId, json);
    }

    /**
     * 推送诊断结果
     */
    public void pushDiagnosisResult(UUID workspaceId, String faultCaseId, String diagnosis, Double confidence) {
        String json = String.format(
                "{\"type\":\"diagnosis_result\",\"data\":{\"faultCaseId\":\"%s\",\"diagnosis\":\"%s\",\"confidence\":%.2f,\"timestamp\":\"%s\"}}",
                faultCaseId, diagnosis.replace("\"", "\\\""), confidence, java.time.Instant.now().toString()
        );
        pushToWorkspace(workspaceId, json);
    }

    private String extractWorkspaceId(String payload) {
        // 简单解析JSON
        int start = payload.indexOf("\"workspaceId\"");
        if (start == -1) return null;
        start = payload.indexOf("\"", start + 14);
        if (start == -1) return null;
        int end = payload.indexOf("\"", start + 1);
        if (end == -1) return null;
        return payload.substring(start + 1, end);
    }
}
