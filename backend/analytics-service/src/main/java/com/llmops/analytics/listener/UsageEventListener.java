package com.llmops.analytics.listener;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.analytics.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

/**
 * 使用量事件监听器
 */
@Slf4j
@Component
@RequiredArgsConstructor
@RocketMQMessageListener(
        topic = "llmops-usage-events",
        consumerGroup = "analytics-service-group",
        nameServer = "${rocketmq.name-server:localhost:9876}"
)
public class UsageEventListener implements RocketMQListener<String> {

    private final AnalyticsService analyticsService;
    private final ObjectMapper objectMapper;

    @Override
    public void onMessage(String message) {
        try {
            log.info("Received usage event: {}", message);
            AnalyticsService.UsageEvent event = objectMapper.readValue(message, AnalyticsService.UsageEvent.class);
            analyticsService.recordUsage(event);
        } catch (Exception e) {
            log.error("Failed to process usage event: {}", message, e);
        }
    }
}
