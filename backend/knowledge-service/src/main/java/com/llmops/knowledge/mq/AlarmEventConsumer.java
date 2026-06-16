package com.llmops.knowledge.mq;

import com.llmops.knowledge.dto.FaultCaseEventTriggerRequestDTO;
import com.llmops.knowledge.mq.dto.AlarmEventDTO;
import com.llmops.knowledge.service.FaultCaseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;

/**
 * 设备告警事件消费者
 * 消费 MQ 告警事件，触发自动建案
 * 含告警聚合去重：同设备同故障类型 60 秒内只建一个案例
 */
@Slf4j
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "rocketmq.consumer.enabled", havingValue = "true", matchIfMissing = false)
@Component
@RequiredArgsConstructor
/*@RocketMQMessageListener(...) disabled for local dev*/
public class AlarmEventConsumer implements RocketMQListener<AlarmEventDTO> {

    /** 告警聚合窗口（60秒内相同告警不重复建案） */
    private static final Duration DEDUP_WINDOW = Duration.ofSeconds(60);

    private static final String DEDUP_KEY_PREFIX = "alarm:dedup:";

    private final FaultCaseService faultCaseService;
    private final RedissonClient redissonClient;

    @Override
    public void onMessage(AlarmEventDTO event) {
        log.info("Received alarm event from MQ: equipmentId={}, alarmCode={}, workspaceId={}",
            event.getEquipmentId(), event.getAlarmCode(), event.getWorkspaceId());

        // 告警聚合：同 workspaceId + equipmentId + alarmCode，60 秒内只建一次案例
        String dedupKey = DEDUP_KEY_PREFIX
            + event.getWorkspaceId() + ":"
            + event.getEquipmentId() + ":"
            + event.getAlarmCode();

        RBucket<String> bucket = redissonClient.getBucket(dedupKey);
        boolean acquired = bucket.setIfAbsent("1", DEDUP_WINDOW);

        if (!acquired) {
            log.info("Alarm deduped (within {}s window), skip case creation: key={}",
                DEDUP_WINDOW.getSeconds(), dedupKey);
            return;
        }

        try {
            UUID workspaceId = UUID.fromString(event.getWorkspaceId());

            FaultCaseEventTriggerRequestDTO request = new FaultCaseEventTriggerRequestDTO();
            request.setEquipmentId(UUID.fromString(event.getEquipmentId()));
            request.setAlarmCode(event.getAlarmCode());
            request.setAlarmMessage(event.getAlarmMessage());
            request.setSeverity(event.getSeverity());

            faultCaseService.triggerFromEvent(workspaceId, "system", request);
            log.info("Auto case created from MQ alarm: equipmentId={}, alarmCode={}",
                event.getEquipmentId(), event.getAlarmCode());

        } catch (Exception e) {
            // 建案失败时清除去重 key，允许下次重试
            bucket.delete();
            log.error("Failed to create case from alarm event, dedup key released: {}",
                e.getMessage(), e);
            throw e; // 让 RocketMQ 重试
        }
    }
}
