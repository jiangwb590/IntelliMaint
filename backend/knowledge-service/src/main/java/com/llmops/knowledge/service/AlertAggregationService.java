package com.llmops.knowledge.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.knowledge.entity.AlertGroup;
import com.llmops.knowledge.entity.AlertRecord;
import com.llmops.knowledge.repository.AlertGroupRepository;
import com.llmops.knowledge.repository.AlertRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * 告警聚合服务
 * 将同一设备、同一时间窗口内的告警归为一组
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AlertAggregationService {

    private final AlertGroupRepository alertGroupRepository;
    private final AlertRecordRepository alertRecordRepository;
    private final ObjectMapper objectMapper;

    /** 聚合时间窗口大小（分钟） */
    private static final int WINDOW_SIZE_MINUTES = 30;

    /**
     * 聚合告警到组
     */
    @Transactional
    public AlertGroup aggregateAlert(AlertRecord alert) {
        // 计算时间窗口起始（向下取整到30分钟）
        LocalDateTime windowStart = floorToWindow(alert.getCreatedAt());

        // 生成 groupKey
        String groupKey = alert.getEquipmentId().toString() + ":" + windowStart.toString();

        // 查找或创建告警组
        Optional<AlertGroup> existingGroup = alertGroupRepository.findByGroupKey(groupKey);

        AlertGroup group;
        if (existingGroup.isPresent()) {
            group = existingGroup.get();
            updateGroup(group, alert);
        } else {
            group = createGroup(alert, groupKey, windowStart);
        }

        // 设置告警的 alertGroupId
        alert.setAlertGroupId(group.getId());
        alertRecordRepository.save(alert);

        return alertGroupRepository.save(group);
    }

    /**
     * 处理告警组
     */
    @Transactional
    public AlertGroup resolveGroup(UUID groupId) {
        AlertGroup group = alertGroupRepository.findById(groupId)
                .orElseThrow(() -> new IllegalArgumentException("告警组不存在: " + groupId));

        group.setResolved(true);
        return alertGroupRepository.save(group);
    }

    /**
     * 获取活跃告警组列表
     */
    public List<AlertGroup> getActiveAlertGroups(UUID workspaceId) {
        return alertGroupRepository.findByWorkspaceIdAndResolvedFalseOrderByCreatedAtDesc(workspaceId);
    }

    /**
     * 获取所有告警组列表
     */
    public List<AlertGroup> getAlertGroups(UUID workspaceId) {
        return alertGroupRepository.findByWorkspaceIdOrderByCreatedAtDesc(workspaceId);
    }

    /**
     * 获取告警组详情（含子告警）
     */
    public AlertGroupDetail getGroupDetail(UUID groupId) {
        AlertGroup group = alertGroupRepository.findById(groupId)
                .orElseThrow(() -> new IllegalArgumentException("告警组不存在: " + groupId));

        List<AlertRecord> childAlerts = alertRecordRepository.findByAlertGroupIdOrderByCreatedAtAsc(groupId);

        return new AlertGroupDetail(group, childAlerts);
    }

    // ================== 内部方法 ==================

    private AlertGroup createGroup(AlertRecord alert, String groupKey, LocalDateTime windowStart) {
        Set<String> alertTypeSet = new HashSet<>();
        if (alert.getAlertType() != null) {
            alertTypeSet.add(alert.getAlertType());
        }

        String alertTypesJson = serializeAlertTypes(alertTypeSet);

        String summary = buildSummary(alert, 1);

        return AlertGroup.builder()
                .workspaceId(alert.getWorkspaceId())
                .groupKey(groupKey)
                .equipmentId(alert.getEquipmentId())
                .alertCount(1)
                .highestLevel(alert.getAlertLevel())
                .alertTypes(alertTypesJson)
                .timeWindowStart(windowStart)
                .timeWindowEnd(windowStart.plusMinutes(WINDOW_SIZE_MINUTES))
                .summary(summary)
                .resolved(false)
                .build();
    }

    private void updateGroup(AlertGroup group, AlertRecord alert) {
        // 更新告警数量
        group.setAlertCount(group.getAlertCount() + 1);

        // 更新最高级别
        if (compareLevels(alert.getAlertLevel(), group.getHighestLevel()) > 0) {
            group.setHighestLevel(alert.getAlertLevel());
        }

        // 更新告警类型集合
        Set<String> alertTypeSet = deserializeAlertTypes(group.getAlertTypes());
        if (alert.getAlertType() != null) {
            alertTypeSet.add(alert.getAlertType());
        }
        group.setAlertTypes(serializeAlertTypes(alertTypeSet));

        // 更新时间窗口
        if (alert.getCreatedAt() != null && alert.getCreatedAt().isAfter(group.getTimeWindowEnd())) {
            group.setTimeWindowEnd(alert.getCreatedAt());
        }

        // 更新摘要
        group.setSummary(buildSummary(alert, group.getAlertCount()));
    }

    private LocalDateTime floorToWindow(LocalDateTime time) {
        if (time == null) {
            time = LocalDateTime.now();
        }
        int minute = time.getMinute();
        int windowIndex = minute / WINDOW_SIZE_MINUTES;
        return time.withMinute(windowIndex * WINDOW_SIZE_MINUTES)
                .withSecond(0)
                .withNano(0);
    }

    private int compareLevels(String level1, String level2) {
        return getLevelOrder(level1) - getLevelOrder(level2);
    }

    private int getLevelOrder(String level) {
        if (level == null) return 0;
        return switch (level) {
            case "emergency" -> 4;
            case "critical" -> 3;
            case "warning" -> 2;
            case "info" -> 1;
            default -> 0;
        };
    }

    private String buildSummary(AlertRecord alert, int count) {
        if (count <= 1) {
            return alert.getTitle();
        }
        return String.format("设备产生 %d 条告警，最高级别: %s", count,
                getLevelText(alert.getAlertLevel()));
    }

    private String getLevelText(String level) {
        return switch (level) {
            case "emergency" -> "紧急";
            case "critical" -> "严重";
            case "warning" -> "警告";
            case "info" -> "提示";
            default -> level;
        };
    }

    private Set<String> deserializeAlertTypes(String json) {
        if (json == null || json.isEmpty()) {
            return new HashSet<>();
        }
        try {
            return new HashSet<>(objectMapper.readValue(json, List.class));
        } catch (Exception e) {
            return new HashSet<>();
        }
    }

    private String serializeAlertTypes(Set<String> types) {
        if (types == null || types.isEmpty()) {
            return "[]";
        }
        try {
            return objectMapper.writeValueAsString(types);
        } catch (Exception e) {
            return "[]";
        }
    }

    /**
     * 告警组详情
     */
    public record AlertGroupDetail(AlertGroup group, List<AlertRecord> alerts) {}
}
