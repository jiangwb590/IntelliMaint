package com.llmops.workflow.engine.node;

import com.llmops.workflow.dto.WorkflowNode;
import com.llmops.workflow.engine.ExecutionContext;
import com.llmops.workflow.engine.NodeExecutionResult;
import com.llmops.workflow.engine.NodeExecutor;
import com.llmops.workflow.service.NotificationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 错误处理节点执行器
 * 用于捕获和处理其他节点执行失败时的异常
 * 支持多种通知渠道：Webhook、钉钉、企业微信、飞书、Slack、邮件
 */
@Slf4j
@Component
public class ErrorNodeExecutor implements NodeExecutor {

    @Autowired
    private NotificationService notificationService;

    @Override
    public String getNodeType() {
        return "error";
    }

    @Override
    public NodeExecutionResult execute(WorkflowNode node, ExecutionContext context) {
        log.info("===== 错误处理节点开始执行 =====");
        log.info("节点ID: {}", node.getId());
        
        // 获取配置
        Map<String, Object> dataConfig = node.getData() != null ? 
            (Map<String, Object>) node.getData().get("config") : null;
        Map<String, Object> config = (dataConfig != null && !dataConfig.isEmpty()) ? dataConfig : new HashMap<>();
        
        log.info("节点配置: {}", config);
        
        // 获取错误信息（从上下文中获取上一个节点的错误信息）
        String errorMessage = (String) context.getVariable("errorMessage");
        String errorNode = (String) context.getVariable("errorNode");
        String errorType = (String) context.getVariable("errorType");
        String errorStack = (String) context.getVariable("errorStack");
        
        log.info("错误信息: {}", errorMessage);
        log.info("错误节点: {}", errorNode);
        log.info("错误类型: {}", errorType);
        
        // 获取处理方式
        String action = (String) config.getOrDefault("action", "log");
        String customMessage = (String) config.get("customMessage");
        String defaultValue = (String) config.get("defaultValue");
        String severity = (String) config.getOrDefault("severity", "error");
        
        // 获取通知配置
        List<NotificationService.NotificationChannel> channels = parseNotificationChannels(config);
        
        // 根据处理方式执行不同的逻辑
        Map<String, Object> outputs = new HashMap<>();
        // 注意：ConcurrentHashMap 不允许 null 值，所以需要检查
        outputs.put("errorMessage", errorMessage != null ? errorMessage : "");
        outputs.put("errorNode", errorNode != null ? errorNode : "");
        outputs.put("errorType", errorType != null ? errorType : "");
        outputs.put("errorStack", errorStack != null ? errorStack : "");
        outputs.put("handled", true);
        
        // 记录错误日志
        log.error("工作流执行错误 - 节点: {}, 类型: {}, 信息: {}", 
                errorNode != null ? errorNode : "unknown", 
                errorType != null ? errorType : "unknown", 
                errorMessage != null ? errorMessage : "no message");
        
        switch (action) {
            case "log":
                // 仅记录日志 - 已在上面记录
                outputs.put("result", "error_logged");
                break;
                
            case "default":
                // 返回默认值
                log.info("使用默认值替代错误结果: {}", defaultValue);
                outputs.put("result", defaultValue != null ? defaultValue : "");
                outputs.put("usedDefault", true);
                break;
                
            case "retry":
                // 标记需要重试
                log.info("标记节点 {} 需要重试", errorNode != null ? errorNode : "unknown");
                outputs.put("result", "retry_required");
                if (errorNode != null) {
                    outputs.put("retryNode", errorNode);
                }
                break;
                
            case "notify":
                // 发送通知
                log.info("发送错误通知...");
                boolean notified = sendNotification(context, errorNode, errorType, errorMessage, errorStack, severity, channels, customMessage);
                outputs.put("result", notified ? "notified" : "notify_failed");
                outputs.put("notificationSent", notified);
                break;
                
            case "notify_and_default":
                // 发送通知 + 返回默认值
                log.info("发送错误通知并使用默认值...");
                sendNotification(context, errorNode, errorType, errorMessage, errorStack, severity, channels, customMessage);
                outputs.put("result", defaultValue != null ? defaultValue : "");
                outputs.put("usedDefault", true);
                outputs.put("notificationSent", true);
                break;
                
            case "custom":
                // 自定义处理
                log.info("自定义错误处理: {}", customMessage);
                outputs.put("result", customMessage != null ? customMessage : "自定义处理完成");
                break;
                
            default:
                outputs.put("result", "handled");
        }
        
        log.info("错误处理完成，输出: {}", outputs);
        
        return NodeExecutionResult.builder()
                .success(true)
                .outputs(outputs)
                .build();
    }

    /**
     * 解析通知渠道配置
     */
    @SuppressWarnings("unchecked")
    private List<NotificationService.NotificationChannel> parseNotificationChannels(Map<String, Object> config) {
        List<NotificationService.NotificationChannel> channels = new ArrayList<>();
        
        Object channelsConfig = config.get("channels");
        if (channelsConfig instanceof List) {
            for (Object channelObj : (List<?>) channelsConfig) {
                if (channelObj instanceof Map) {
                    Map<String, Object> channelMap = (Map<String, Object>) channelObj;
                    
                    NotificationService.NotificationChannel channel = new NotificationService.NotificationChannel();
                    channel.setType((String) channelMap.get("type"));
                    channel.setUrl((String) channelMap.get("url"));
                    channel.setSecret((String) channelMap.get("secret"));
                    
                    // 解析 atMobiles
                    Object atMobiles = channelMap.get("atMobiles");
                    if (atMobiles instanceof List) {
                        List<String> mobiles = new ArrayList<>();
                        for (Object mobile : (List<?>) atMobiles) {
                            if (mobile != null) {
                                mobiles.add(mobile.toString());
                            }
                        }
                        channel.setAtMobiles(mobiles);
                    }
                    
                    // 解析 recipients
                    Object recipients = channelMap.get("recipients");
                    if (recipients instanceof List) {
                        List<String> recipientList = new ArrayList<>();
                        for (Object recipient : (List<?>) recipients) {
                            if (recipient != null) {
                                recipientList.add(recipient.toString());
                            }
                        }
                        channel.setRecipients(recipientList);
                    }
                    
                    // 解析 headers
                    Object headers = channelMap.get("headers");
                    if (headers instanceof Map) {
                        Map<String, String> headerMap = new HashMap<>();
                        for (Map.Entry<String, Object> entry : ((Map<String, Object>) headers).entrySet()) {
                            if (entry.getValue() != null) {
                                headerMap.put(entry.getKey(), entry.getValue().toString());
                            }
                        }
                        channel.setHeaders(headerMap);
                    }
                    
                    channels.add(channel);
                }
            }
        }
        
        // 快捷配置：单个 webhook URL
        String webhookUrl = (String) config.get("webhookUrl");
        if (webhookUrl != null && !webhookUrl.isEmpty()) {
            NotificationService.NotificationChannel webhook = new NotificationService.NotificationChannel();
            webhook.setType("webhook");
            webhook.setUrl(webhookUrl);
            channels.add(webhook);
        }
        
        // 快捷配置：钉钉
        String dingtalkUrl = (String) config.get("dingtalkUrl");
        if (dingtalkUrl != null && !dingtalkUrl.isEmpty()) {
            NotificationService.NotificationChannel dingtalk = new NotificationService.NotificationChannel();
            dingtalk.setType("dingtalk");
            dingtalk.setUrl(dingtalkUrl);
            channels.add(dingtalk);
        }
        
        // 快捷配置：企业微信
        String wecomUrl = (String) config.get("wecomUrl");
        if (wecomUrl != null && !wecomUrl.isEmpty()) {
            NotificationService.NotificationChannel wecom = new NotificationService.NotificationChannel();
            wecom.setType("wecom");
            wecom.setUrl(wecomUrl);
            channels.add(wecom);
        }
        
        return channels;
    }

    /**
     * 发送通知
     */
    private boolean sendNotification(ExecutionContext context, String errorNode, String errorType, 
                                     String errorMessage, String errorStack, String severity,
                                     List<NotificationService.NotificationChannel> channels, String customMessage) {
        if (channels.isEmpty()) {
            log.warn("[ErrorNodeExecutor] 没有配置通知渠道，跳过通知");
            return false;
        }
        
        try {
            NotificationService.NotificationRequest request = new NotificationService.NotificationRequest();
            
            // 从上下文获取工作流信息
            request.setWorkflowId((String) context.getVariable("workflowId"));
            request.setWorkflowName((String) context.getVariable("workflowName"));
            request.setExecutionId(context.getExecutionId() != null ? context.getExecutionId().toString() : null);
            request.setNodeId(errorNode);
            request.setNodeName(errorNode);
            request.setErrorType(errorType != null ? errorType : "unknown");
            request.setErrorMessage(customMessage != null ? customMessage : errorMessage);
            request.setErrorStack(errorStack);
            request.setSeverity(severity);
            request.setChannels(channels);
            
            NotificationService.NotificationResult result = notificationService.sendErrorNotification(request);
            
            log.info("[ErrorNodeExecutor] 通知发送完成: 成功={}, 失败={}", 
                    result.getSuccessCount(), result.getFailCount());
            
            return result.isSuccess();
        } catch (Exception e) {
            log.error("[ErrorNodeExecutor] 发送通知失败: {}", e.getMessage(), e);
            return false;
        }
    }
}