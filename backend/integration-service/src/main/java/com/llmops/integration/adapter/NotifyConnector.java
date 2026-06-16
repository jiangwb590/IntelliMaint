package com.llmops.integration.adapter;

import com.llmops.integration.connector.AbstractConnector;
import com.llmops.integration.connector.Connector;
import com.llmops.integration.dto.SyncResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 通知平台连接器
 * 支持钉钉、企业微信、飞书等通知推送
 */
@Slf4j
public class NotifyConnector extends AbstractConnector {

    public enum NotifyPlatform {
        DINGTALK("钉钉"),
        WECOM("企业微信"),
        FEISHU("飞书"),
        WEBHOOK("自定义Webhook");

        private final String description;

        NotifyPlatform(String description) {
            this.description = description;
        }

        public String getDescription() {
            return description;
        }
    }

    private WebClient webClient;
    private NotifyPlatform platform;
    private String webhookUrl;
    private String secret;
    private String appId;
    private String appSecret;

    @Override
    public ConnectorType getType() {
        return ConnectorType.NOTIFY;
    }

    @Override
    protected void doInitialize(Map<String, Object> config) throws Exception {
        String platformStr = (String) config.get("platform");
        this.platform = NotifyPlatform.valueOf(platformStr != null ? platformStr.toUpperCase() : "WEBHOOK");
        this.webhookUrl = (String) config.get("webhookUrl");
        this.secret = (String) config.get("secret");
        this.appId = (String) config.get("appId");
        this.appSecret = (String) config.get("appSecret");

        if (webhookUrl == null || webhookUrl.isEmpty()) {
            throw new IllegalArgumentException("webhookUrl is required");
        }

        this.webClient = WebClient.builder()
                .baseUrl(webhookUrl)
                .defaultHeader("Content-Type", "application/json")
                .build();

        log.info("[NotifyConnector] Initialized for platform={}", platform);
    }

    @Override
    protected boolean doTestConnection() throws Exception {
        try {
            // 发送测试消息
            Map<String, Object> testMessage = buildTestMessage();
            String result = webClient.post()
                    .bodyValue(testMessage)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();
            log.info("[NotifyConnector] Test message sent, response: {}", result);
            return true;
        } catch (Exception e) {
            log.warn("[NotifyConnector] Test connection failed: {}", e.getMessage());
            return false;
        }
    }

    @Override
    protected SyncResult doSync(SyncType syncType) throws Exception {
        // 通知连接器不需要同步，直接返回成功
        return SyncResult.success(connectorId, "NOTIFY", 0);
    }

    @Override
    protected void doShutdown() throws Exception {
        log.info("[NotifyConnector] Shutdown completed");
    }

    // ================== 消息发送方法 ==================

    /**
     * 发送文本消息
     */
    public boolean sendTextMessage(String content) {
        return sendTextMessage(content, null);
    }

    /**
     * 发送文本消息（指定@人员）
     */
    public boolean sendTextMessage(String content, List<String> atUserIds) {
        try {
            Map<String, Object> message = buildTextMessage(content, atUserIds);
            String result = webClient.post()
                    .bodyValue(message)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();
            log.info("[NotifyConnector] Text message sent, response: {}", result);
            return true;
        } catch (Exception e) {
            log.error("[NotifyConnector] Failed to send text message: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * 发送Markdown消息
     */
    public boolean sendMarkdownMessage(String title, String content) {
        return sendMarkdownMessage(title, content, null);
    }

    /**
     * 发送Markdown消息（指定@人员）
     */
    public boolean sendMarkdownMessage(String title, String content, List<String> atUserIds) {
        try {
            Map<String, Object> message = buildMarkdownMessage(title, content, atUserIds);
            String result = webClient.post()
                    .bodyValue(message)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();
            log.info("[NotifyConnector] Markdown message sent, response: {}", result);
            return true;
        } catch (Exception e) {
            log.error("[NotifyConnector] Failed to send markdown message: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * 发送卡片消息
     */
    public boolean sendCardMessage(CardMessage card) {
        try {
            Map<String, Object> message = buildCardMessage(card);
            String result = webClient.post()
                    .bodyValue(message)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();
            log.info("[NotifyConnector] Card message sent, response: {}", result);
            return true;
        } catch (Exception e) {
            log.error("[NotifyConnector] Failed to send card message: {}", e.getMessage(), e);
            return false;
        }
    }

    // ================== 消息构建方法 ==================

    private Map<String, Object> buildTestMessage() {
        Map<String, Object> message = new HashMap<>();
        message.put("msgtype", "text");

        Map<String, Object> text = new HashMap<>();
        text.put("content", "【LLMOps平台】连接测试成功");
        message.put("text", text);

        return message;
    }

    private Map<String, Object> buildTextMessage(String content, List<String> atUserIds) {
        Map<String, Object> message = new HashMap<>();
        message.put("msgtype", "text");

        Map<String, Object> text = new HashMap<>();
        text.put("content", content);
        message.put("text", text);

        if (atUserIds != null && !atUserIds.isEmpty()) {
            Map<String, Object> at = new HashMap<>();
            at.put("atUserIds", atUserIds);
            message.put("at", at);
        }

        return message;
    }

    private Map<String, Object> buildMarkdownMessage(String title, String content, List<String> atUserIds) {
        Map<String, Object> message = new HashMap<>();
        message.put("msgtype", "markdown");

        Map<String, Object> markdown = new HashMap<>();
        markdown.put("title", title);
        markdown.put("text", content);
        message.put("markdown", markdown);

        if (atUserIds != null && !atUserIds.isEmpty()) {
            Map<String, Object> at = new HashMap<>();
            at.put("atUserIds", atUserIds);
            message.put("at", at);
        }

        return message;
    }

    private Map<String, Object> buildCardMessage(CardMessage card) {
        Map<String, Object> message = new HashMap<>();
        message.put("msgtype", "actionCard");

        Map<String, Object> actionCard = new HashMap<>();
        actionCard.put("title", card.getTitle());
        actionCard.put("text", card.getContent());
        actionCard.put("btnOrientation", "1");

        if (card.getButtons() != null && !card.getButtons().isEmpty()) {
            actionCard.put("btns", card.getButtons());
        }

        message.put("actionCard", actionCard);
        return message;
    }

    // ================== 内部类 ==================

    /**
     * 卡片消息
     */
    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class CardMessage {
        private String title;
        private String content;
        private List<Map<String, String>> buttons;
    }
}
