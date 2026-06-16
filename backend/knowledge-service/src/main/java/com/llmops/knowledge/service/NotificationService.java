package com.llmops.knowledge.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.knowledge.entity.AlertRecord;
import com.llmops.knowledge.entity.AlertRule;
import com.llmops.knowledge.repository.AlertRecordRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 通知服务
 * 支持多种通知渠道：站内消息、邮件、企业微信、钉钉
 */
@Slf4j
@Service
public class NotificationService {

    private final AlertRecordRepository alertRecordRepository;
    private final ObjectMapper objectMapper;

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Autowired(required = false)
    private RestTemplate restTemplate;

    @Value("${notification.email.enabled:false}")
    private boolean emailEnabled;

    @Value("${notification.email.from:}")
    private String emailFrom;

    @Value("${notification.wechat.webhook:}")
    private String wechatWebhook;

    @Value("${notification.dingtalk.webhook:}")
    private String dingtalkWebhook;

    public NotificationService(AlertRecordRepository alertRecordRepository, ObjectMapper objectMapper) {
        this.alertRecordRepository = alertRecordRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * 发送通知（异步）
     */
    @Async
    public void sendNotification(AlertRecord alert, AlertRule rule) {
        String[] channels = rule.getNotificationChannels();
        if (channels == null || channels.length == 0) {
            log.warn("预警规则未配置通知渠道: ruleId={}", rule.getId());
            return;
        }

        boolean anySuccess = false;
        List<String> errors = new ArrayList<>();

        for (String channel : channels) {
            try {
                boolean success = sendToChannel(alert, rule, channel);
                if (success) {
                    anySuccess = true;
                    log.info("通知发送成功: channel={}, alertId={}", channel, alert.getId());
                }
            } catch (Exception e) {
                String error = channel + ": " + e.getMessage();
                errors.add(error);
                log.error("通知发送失败: channel={}, alertId={}, error={}", channel, alert.getId(), e.getMessage());
            }
        }

        // 更新通知状态
        alert.setNotificationSentAt(LocalDateTime.now());
        if (anySuccess) {
            alert.setNotificationStatus("sent");
        } else {
            alert.setNotificationStatus("failed");
            alert.setNotificationError(String.join("; ", errors));
        }
        alertRecordRepository.save(alert);
    }

    /**
     * 发送到指定渠道
     */
    private boolean sendToChannel(AlertRecord alert, AlertRule rule, String channel) {
        return switch (channel.toLowerCase()) {
            case "email" -> sendEmail(alert, rule);
            case "wechat" -> sendWechat(alert);
            case "dingtalk" -> sendDingtalk(alert);
            case "sms" -> sendSms(alert, rule);
            default -> {
                log.warn("未知的通知渠道: {}", channel);
                yield false;
            }
        };
    }

    /**
     * 发送邮件通知
     */
    private boolean sendEmail(AlertRecord alert, AlertRule rule) {
        if (!emailEnabled || mailSender == null) {
            log.debug("邮件通知未启用或未配置邮件服务器");
            return false;
        }

        String[] recipients = rule.getRecipients();
        if (recipients == null || recipients.length == 0) {
            log.warn("未配置邮件接收人");
            return false;
        }

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(emailFrom);
            message.setTo(recipients);
            message.setSubject(alert.getTitle());
            message.setText(alert.getMessage());
            
            mailSender.send(message);
            return true;
        } catch (Exception e) {
            log.error("邮件发送失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 发送企业微信通知
     */
    private boolean sendWechat(AlertRecord alert) {
        if (restTemplate == null) {
            log.debug("RestTemplate未配置");
            return false;
        }
        if (wechatWebhook == null || wechatWebhook.isEmpty()) {
            log.debug("企业微信Webhook未配置");
            return false;
        }

        try {
            Map<String, Object> content = new LinkedHashMap<>();
            content.put("msgtype", "markdown");

            Map<String, String> markdown = new LinkedHashMap<>();
            markdown.put("content", formatWechatMessage(alert));
            content.put("markdown", markdown);

            restTemplate.postForEntity(wechatWebhook, content, String.class);
            return true;
        } catch (Exception e) {
            log.error("企业微信通知发送失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 发送钉钉通知
     */
    private boolean sendDingtalk(AlertRecord alert) {
        if (restTemplate == null) {
            log.debug("RestTemplate未配置");
            return false;
        }
        if (dingtalkWebhook == null || dingtalkWebhook.isEmpty()) {
            log.debug("钉钉Webhook未配置");
            return false;
        }

        try {
            Map<String, Object> content = new LinkedHashMap<>();
            content.put("msgtype", "markdown");

            Map<String, String> markdown = new LinkedHashMap<>();
            markdown.put("title", alert.getTitle());
            markdown.put("text", formatDingtalkMessage(alert));
            content.put("markdown", markdown);

            restTemplate.postForEntity(dingtalkWebhook, content, String.class);
            return true;
        } catch (Exception e) {
            log.error("钉钉通知发送失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 发送短信通知
     */
    private boolean sendSms(AlertRecord alert, AlertRule rule) {
        // TODO: 集成短信网关
        log.info("短信通知暂未实现: alertId={}", alert.getId());
        return false;
    }

    /**
     * 格式化企业微信消息
     */
    private String formatWechatMessage(AlertRecord alert) {
        StringBuilder sb = new StringBuilder();
        sb.append("## ").append(alert.getTitle()).append("\n\n");
        sb.append(alert.getMessage());
        sb.append("\n\n---\n");
        sb.append("时间: ").append(LocalDateTime.now().toString());
        return sb.toString();
    }

    /**
     * 格式化钉钉消息
     */
    private String formatDingtalkMessage(AlertRecord alert) {
        StringBuilder sb = new StringBuilder();
        sb.append("### ").append(alert.getTitle()).append("\n\n");
        sb.append(alert.getMessage());
        sb.append("\n\n---\n");
        sb.append("**时间**: ").append(LocalDateTime.now().toString());
        return sb.toString();
    }

    /**
     * 批量发送通知
     */
    public void sendBatchNotifications(List<AlertRecord> alerts, AlertRule rule) {
        for (AlertRecord alert : alerts) {
            sendNotification(alert, rule);
        }
    }
}
