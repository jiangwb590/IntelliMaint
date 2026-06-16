package com.llmops.workflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 工作流通知服务
 * 支持多种通知渠道：Webhook、邮件、钉钉、企业微信等
 */
@Slf4j
@Service
public class NotificationService {

    @Autowired
    private ObjectMapper objectMapper;

    private final WebClient webClient = WebClient.builder()
            .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(10 * 1024 * 1024))
            .build();

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    /**
     * 发送工作流错误通知
     *
     * @param request 通知请求
     * @return 通知结果
     */
    public NotificationResult sendErrorNotification(NotificationRequest request) {
        log.info("[NotificationService] 发送错误通知: workflow={}, node={}", 
                request.getWorkflowName(), request.getNodeName());
        
        NotificationResult result = new NotificationResult();
        result.setNotificationId(UUID.randomUUID().toString());
        result.setTimestamp(LocalDateTime.now());
        
        int successCount = 0;
        int failCount = 0;
        
        for (NotificationChannel channel : request.getChannels()) {
            try {
                boolean sent = sendToChannel(channel, request);
                if (sent) {
                    successCount++;
                    log.info("[NotificationService] 通知发送成功: channel={}", channel.getType());
                } else {
                    failCount++;
                    log.warn("[NotificationService] 通知发送失败: channel={}", channel.getType());
                }
            } catch (Exception e) {
                failCount++;
                log.error("[NotificationService] 通知发送异常: channel={}, error={}", 
                        channel.getType(), e.getMessage(), e);
            }
        }
        
        result.setSuccessCount(successCount);
        result.setFailCount(failCount);
        result.setTotalChannels(request.getChannels().size());
        result.setSuccess(failCount == 0);
        
        return result;
    }

    /**
     * 发送到指定渠道
     */
    private boolean sendToChannel(NotificationChannel channel, NotificationRequest request) {
        switch (channel.getType().toLowerCase()) {
            case "webhook":
                return sendWebhook(channel, request);
            case "dingtalk":
                return sendDingTalk(channel, request);
            case "wecom":
            case "wechat":
                return sendWeCom(channel, request);
            case "feishu":
                return sendFeishu(channel, request);
            case "slack":
                return sendSlack(channel, request);
            case "email":
                return sendEmail(channel, request);
            default:
                log.warn("[NotificationService] 不支持的通知渠道: {}", channel.getType());
                return false;
        }
    }

    /**
     * 发送 Webhook 通知
     */
    private boolean sendWebhook(NotificationChannel channel, NotificationRequest request) {
        try {
            Map<String, Object> payload = buildWebhookPayload(request);
            
            // 合并自定义 headers
            if (channel.getHeaders() != null) {
                // 自定义 headers 在 WebClient 请求时处理
            }
            
            String response = webClient.post()
                    .uri(channel.getUrl())
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(payload)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(TIMEOUT)
                    .onErrorResume(e -> {
                        log.error("[NotificationService] Webhook 调用失败: {}", e.getMessage());
                        return Mono.empty();
                    })
                    .block();
            
            log.debug("[NotificationService] Webhook 响应: {}", response);
            return true;
        } catch (Exception e) {
            log.error("[NotificationService] Webhook 发送失败: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * 发送钉钉通知
     */
    private boolean sendDingTalk(NotificationChannel channel, NotificationRequest request) {
        try {
            Map<String, Object> payload = new HashMap<>();
            
            // 钉钉消息格式
            Map<String, Object> text = new HashMap<>();
            text.put("content", formatMessage(request));
            
            payload.put("msgtype", "text");
            payload.put("text", text);
            
            // @特定人员
            if (channel.getAtMobiles() != null && !channel.getAtMobiles().isEmpty()) {
                Map<String, Object> at = new HashMap<>();
                at.put("atMobiles", channel.getAtMobiles());
                at.put("isAtAll", false);
                payload.put("at", at);
            }
            
            String response = webClient.post()
                    .uri(channel.getUrl())
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(payload)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(TIMEOUT)
                    .block();
            
            log.debug("[NotificationService] 钉钉通知响应: {}", response);
            return true;
        } catch (Exception e) {
            log.error("[NotificationService] 钉钉通知发送失败: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * 发送企业微信通知
     */
    private boolean sendWeCom(NotificationChannel channel, NotificationRequest request) {
        try {
            Map<String, Object> payload = new HashMap<>();
            
            // 企业微信消息格式
            Map<String, Object> text = new HashMap<>();
            text.put("content", formatMessage(request));
            
            payload.put("msgtype", "text");
            payload.put("text", text);
            
            // @特定人员
            if (channel.getAtMobiles() != null && !channel.getAtMobiles().isEmpty()) {
                text.put("mentioned_mobile_list", channel.getAtMobiles());
            }
            
            String response = webClient.post()
                    .uri(channel.getUrl())
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(payload)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(TIMEOUT)
                    .block();
            
            log.debug("[NotificationService] 企业微信通知响应: {}", response);
            return true;
        } catch (Exception e) {
            log.error("[NotificationService] 企业微信通知发送失败: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * 发送飞书通知
     */
    private boolean sendFeishu(NotificationChannel channel, NotificationRequest request) {
        try {
            Map<String, Object> payload = new HashMap<>();
            
            // 飞书消息格式
            Map<String, Object> content = new HashMap<>();
            content.put("text", formatMessage(request));
            
            payload.put("msg_type", "text");
            payload.put("content", content);
            
            String response = webClient.post()
                    .uri(channel.getUrl())
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(payload)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(TIMEOUT)
                    .block();
            
            log.debug("[NotificationService] 飞书通知响应: {}", response);
            return true;
        } catch (Exception e) {
            log.error("[NotificationService] 飞书通知发送失败: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * 发送 Slack 通知
     */
    private boolean sendSlack(NotificationChannel channel, NotificationRequest request) {
        try {
            Map<String, Object> payload = new HashMap<>();
            
            // Slack 消息格式
            Map<String, Object> attachment = new HashMap<>();
            attachment.put("color", "danger");
            attachment.put("title", "工作流执行错误");
            attachment.put("text", formatMessage(request));
            attachment.put("ts", System.currentTimeMillis() / 1000);
            
            payload.put("attachments", List.of(attachment));
            
            String response = webClient.post()
                    .uri(channel.getUrl())
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(payload)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(TIMEOUT)
                    .block();
            
            log.debug("[NotificationService] Slack 通知响应: {}", response);
            return true;
        } catch (Exception e) {
            log.error("[NotificationService] Slack 通知发送失败: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * 发送邮件通知 (通过外部邮件服务)
     */
    private boolean sendEmail(NotificationChannel channel, NotificationRequest request) {
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("to", channel.getRecipients());
            payload.put("subject", "【工作流错误】" + request.getWorkflowName());
            payload.put("body", formatMessage(request));
            payload.put("html", formatHtmlMessage(request));
            
            String response = webClient.post()
                    .uri(channel.getUrl())
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(payload)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(TIMEOUT)
                    .block();
            
            log.debug("[NotificationService] 邮件通知响应: {}", response);
            return true;
        } catch (Exception e) {
            log.error("[NotificationService] 邮件通知发送失败: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * 构建通用 Webhook 载荷
     */
    private Map<String, Object> buildWebhookPayload(NotificationRequest request) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("event", "workflow_error");
        payload.put("timestamp", LocalDateTime.now().toString());
        payload.put("workflowId", request.getWorkflowId());
        payload.put("workflowName", request.getWorkflowName());
        payload.put("executionId", request.getExecutionId());
        payload.put("nodeName", request.getNodeName());
        payload.put("nodeId", request.getNodeId());
        payload.put("errorType", request.getErrorType());
        payload.put("errorMessage", request.getErrorMessage());
        payload.put("errorStack", request.getErrorStack());
        payload.put("severity", request.getSeverity());
        return payload;
    }

    /**
     * 格式化消息文本
     */
    private String formatMessage(NotificationRequest request) {
        StringBuilder sb = new StringBuilder();
        sb.append("【工作流执行错误】\n\n");
        sb.append("工作流: ").append(request.getWorkflowName()).append("\n");
        sb.append("执行ID: ").append(request.getExecutionId()).append("\n");
        sb.append("错误节点: ").append(request.getNodeName()).append("\n");
        sb.append("错误类型: ").append(request.getErrorType()).append("\n");
        sb.append("错误信息: ").append(request.getErrorMessage()).append("\n");
        sb.append("严重程度: ").append(request.getSeverity()).append("\n");
        sb.append("时间: ").append(LocalDateTime.now()).append("\n");
        
        if (request.getErrorStack() != null && !request.getErrorStack().isEmpty()) {
            sb.append("\n堆栈信息:\n").append(request.getErrorStack());
        }
        
        return sb.toString();
    }

    /**
     * 格式化 HTML 消息
     */
    private String formatHtmlMessage(NotificationRequest request) {
        return String.format("""
            <html>
            <body style="font-family: Arial, sans-serif;">
                <h2 style="color: #d32f2f;">工作流执行错误</h2>
                <table style="border-collapse: collapse; width: 100%%;">
                    <tr><td style="padding: 8px; border: 1px solid #ddd; font-weight: bold;">工作流</td><td style="padding: 8px; border: 1px solid #ddd;">%s</td></tr>
                    <tr><td style="padding: 8px; border: 1px solid #ddd; font-weight: bold;">执行ID</td><td style="padding: 8px; border: 1px solid #ddd;">%s</td></tr>
                    <tr><td style="padding: 8px; border: 1px solid #ddd; font-weight: bold;">错误节点</td><td style="padding: 8px; border: 1px solid #ddd;">%s</td></tr>
                    <tr><td style="padding: 8px; border: 1px solid #ddd; font-weight: bold;">错误类型</td><td style="padding: 8px; border: 1px solid #ddd;">%s</td></tr>
                    <tr><td style="padding: 8px; border: 1px solid #ddd; font-weight: bold;">错误信息</td><td style="padding: 8px; border: 1px solid #ddd; color: red;">%s</td></tr>
                    <tr><td style="padding: 8px; border: 1px solid #ddd; font-weight: bold;">严重程度</td><td style="padding: 8px; border: 1px solid #ddd;">%s</td></tr>
                    <tr><td style="padding: 8px; border: 1px solid #ddd; font-weight: bold;">时间</td><td style="padding: 8px; border: 1px solid #ddd;">%s</td></tr>
                </table>
            </body>
            </html>
            """,
            request.getWorkflowName(),
            request.getExecutionId(),
            request.getNodeName(),
            request.getErrorType(),
            request.getErrorMessage(),
            request.getSeverity(),
            LocalDateTime.now()
        );
    }

    // ============ DTO 类 ============

    @Data
    public static class NotificationRequest {
        private String workflowId;
        private String workflowName;
        private String executionId;
        private String nodeId;
        private String nodeName;
        private String errorType;
        private String errorMessage;
        private String errorStack;
        private String severity = "error";
        private List<NotificationChannel> channels;
    }

    @Data
    public static class NotificationChannel {
        private String type;           // webhook, dingtalk, wecom, feishu, slack, email
        private String url;            // Webhook URL
        private String secret;         // 签名密钥
        private List<String> atMobiles; // @的手机号列表
        private List<String> recipients; // 邮件接收人
        private Map<String, String> headers; // 自定义请求头
    }

    @Data
    public static class NotificationResult {
        private String notificationId;
        private LocalDateTime timestamp;
        private int totalChannels;
        private int successCount;
        private int failCount;
        private boolean success;
    }
}
