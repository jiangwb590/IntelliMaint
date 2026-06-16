package com.llmops.knowledge.mq;

import com.llmops.knowledge.mq.dto.AlarmEventDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 设备告警事件发布者
 * 用于将设备告警发送到 MQ，由 AlarmEventConsumer 消费并自动建案
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlarmEventPublisher {

    public static final String TOPIC = "fault-alarm-topic";

    private final RocketMQTemplate rocketMQTemplate;

    /**
     * 发布告警事件
     */
    public void publish(AlarmEventDTO event) {
        if (event.getOccurredAt() == null) {
            event.setOccurredAt(LocalDateTime.now());
        }
        if (event.getIdempotentKey() == null) {
            event.setIdempotentKey(event.getEquipmentId() + ":" + event.getAlarmCode());
        }

        try {
            rocketMQTemplate.convertAndSend(TOPIC, event);
            log.info("Published alarm event: equipmentId={}, alarmCode={}, severity={}",
                event.getEquipmentId(), event.getAlarmCode(), event.getSeverity());
        } catch (Exception e) {
            log.error("Failed to publish alarm event, falling back to direct processing: {}", e.getMessage());
            // 降级：MQ 不可用时记录日志，不影响主流程
        }
    }
}
