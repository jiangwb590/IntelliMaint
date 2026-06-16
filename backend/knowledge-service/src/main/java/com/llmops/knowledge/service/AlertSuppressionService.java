package com.llmops.knowledge.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.knowledge.entity.AlertRecord;
import com.llmops.knowledge.entity.AlertSuppressionConfig;
import com.llmops.knowledge.repository.AlertRecordRepository;
import com.llmops.knowledge.repository.AlertSuppressionConfigRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 告警抑制服务
 * 负责冷却执行、去重检查和自动升级
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AlertSuppressionService {

    private final AlertSuppressionConfigRepository suppressionConfigRepository;
    private final AlertRecordRepository alertRecordRepository;
    private final ObjectMapper objectMapper;

    /**
     * 判断告警是否应被抑制
     */
    public SuppressionResult shouldSuppress(UUID workspaceId, UUID equipmentId, String alertType,
                                            String alertLevel, UUID ruleId) {
        List<AlertSuppressionConfig> configs = suppressionConfigRepository
                .findByWorkspaceIdAndEnabledTrueOrderByPriorityAsc(workspaceId);

        for (AlertSuppressionConfig config : configs) {
            switch (config.getSuppressionType()) {
                case COOLDOWN -> {
                    SuppressionResult result = checkCooldown(config, equipmentId, ruleId, alertLevel);
                    if (result.suppressed()) {
                        return result;
                    }
                }
                case DEDUP -> {
                    SuppressionResult result = checkDedup(config, workspaceId, equipmentId, alertType);
                    if (result.suppressed()) {
                        return result;
                    }
                }
                default -> { /* ESCALATION handled separately */ }
            }
        }

        return new SuppressionResult(false, null, null);
    }

    /**
     * 冷却检查：同规则同设备在冷却窗口内不再告警
     */
    private SuppressionResult checkCooldown(AlertSuppressionConfig config, UUID equipmentId,
                                            UUID ruleId, String alertLevel) {
        Map<String, Object> configMap = parseConfigJson(config.getConfigJson());
        if (configMap == null) {
            return new SuppressionResult(false, null, null);
        }

        // 确定冷却时间
        int cooldownMinutes = getCooldownMinutes(configMap, alertLevel);
        LocalDateTime cooldownStart = LocalDateTime.now().minusMinutes(cooldownMinutes);

        // 查找同规则同设备最近的非抑制告警
        List<AlertRecord> recent = alertRecordRepository
                .findLatestByEquipmentIdAndRuleId(equipmentId, ruleId, PageRequest.of(0, 1));

        if (!recent.isEmpty()) {
            AlertRecord latest = recent.get(0);
            if (latest.getCreatedAt() != null && latest.getCreatedAt().isAfter(cooldownStart)
                    && !Boolean.TRUE.equals(latest.getSuppressed())) {
                return new SuppressionResult(true, "COOLDOWN", latest.getId());
            }
        }

        return new SuppressionResult(false, null, null);
    }

    /**
     * 去重检查：同设备同类型在窗口内超过阈值则抑制
     */
    private SuppressionResult checkDedup(AlertSuppressionConfig config, UUID workspaceId,
                                         UUID equipmentId, String alertType) {
        Map<String, Object> configMap = parseConfigJson(config.getConfigJson());
        if (configMap == null) {
            return new SuppressionResult(false, null, null);
        }

        int windowMinutes = configMap.containsKey("windowMinutes")
                ? ((Number) configMap.get("windowMinutes")).intValue() : 30;
        int maxPerGroup = configMap.containsKey("maxPerGroup")
                ? ((Number) configMap.get("maxPerGroup")).intValue() : 3;

        LocalDateTime since = LocalDateTime.now().minusMinutes(windowMinutes);
        long count = alertRecordRepository
                .countByEquipmentIdAndAlertTypeAndCreatedAtAfter(equipmentId, alertType, since);

        if (count >= maxPerGroup) {
            // 找到该去重组中最早的未抑制告警作为原始告警
            List<AlertRecord> groupAlerts = alertRecordRepository
                    .findByEquipmentIdAndAlertTypeAndCreatedAtAfterOrderByCreatedAtAsc(
                            equipmentId, alertType, since);
            UUID originalId = groupAlerts.isEmpty() ? null : groupAlerts.get(0).getId();
            return new SuppressionResult(true, "DEDUP", originalId);
        }

        return new SuppressionResult(false, null, null);
    }

    /**
     * 自动升级：定时检查未确认告警，超时则升级
     */
    @Scheduled(fixedRate = 300000) // 每5分钟
    @Transactional
    public void escalateAlerts() {
        log.debug("检查告警自动升级...");

        List<AlertSuppressionConfig> allEscalationConfigs = suppressionConfigRepository
                .findBySuppressionTypeAndEnabledTrue(
                        AlertSuppressionConfig.SuppressionType.ESCALATION);

        for (AlertSuppressionConfig config : allEscalationConfigs) {
            processEscalation(config);
        }
    }

    private void processEscalation(AlertSuppressionConfig config) {
        Map<String, Object> configMap = parseConfigJson(config.getConfigJson());
        if (configMap == null || !configMap.containsKey("rules")) {
            return;
        }

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rules = (List<Map<String, Object>>) configMap.get("rules");

        for (Map<String, Object> rule : rules) {
            String fromLevel = (String) rule.get("fromLevel");
            String toLevel = (String) rule.get("toLevel");
            int afterMinutes = rule.containsKey("afterMinutes")
                    ? ((Number) rule.get("afterMinutes")).intValue() : 30;

            LocalDateTime threshold = LocalDateTime.now().minusMinutes(afterMinutes);

            List<AlertRecord> candidates = alertRecordRepository
                    .findUnacknowledgedByAlertLevelAndCreatedAtBefore(
                            config.getWorkspaceId(), fromLevel, threshold);

            for (AlertRecord original : candidates) {
                // 检查是否已经升级过
                if (original.getEscalatedAt() != null) {
                    continue;
                }

                // 创建升级告警
                AlertRecord escalated = AlertRecord.builder()
                        .workspaceId(original.getWorkspaceId())
                        .ruleId(original.getRuleId())
                        .equipmentId(original.getEquipmentId())
                        .alertLevel(toLevel)
                        .alertType(original.getAlertType())
                        .title("[升级] " + original.getTitle())
                        .message("自动升级自告警 " + original.getId() + ":\n" + original.getMessage())
                        .predictionResultId(original.getPredictionResultId())
                        .sensorData(original.getSensorData())
                        .notificationStatus("pending")
                        .acknowledged(false)
                        .suppressed(false)
                        .escalatedFromId(original.getId())
                        .escalatedAt(LocalDateTime.now())
                        .correlationId("esc-" + original.getId())
                        .build();

                alertRecordRepository.save(escalated);

                // 标记原始告警已升级
                original.setEscalatedAt(LocalDateTime.now());
                alertRecordRepository.save(original);

                log.info("告警自动升级: {} -> {}, fromLevel={}, toLevel={}",
                        original.getId(), escalated.getId(), fromLevel, toLevel);
            }
        }
    }

    /**
     * 手动升级告警
     */
    @Transactional
    public AlertRecord escalateAlert(UUID alertId, String toLevel) {
        AlertRecord original = alertRecordRepository.findById(alertId)
                .orElseThrow(() -> new IllegalArgumentException("告警不存在: " + alertId));

        AlertRecord escalated = AlertRecord.builder()
                .workspaceId(original.getWorkspaceId())
                .ruleId(original.getRuleId())
                .equipmentId(original.getEquipmentId())
                .alertLevel(toLevel)
                .alertType(original.getAlertType())
                .title("[手动升级] " + original.getTitle())
                .message("手动升级自告警 " + original.getId() + ":\n" + original.getMessage())
                .predictionResultId(original.getPredictionResultId())
                .sensorData(original.getSensorData())
                .notificationStatus("pending")
                .acknowledged(false)
                .suppressed(false)
                .escalatedFromId(original.getId())
                .escalatedAt(LocalDateTime.now())
                .correlationId("esc-" + original.getId())
                .build();

        alertRecordRepository.save(escalated);

        original.setEscalatedAt(LocalDateTime.now());
        alertRecordRepository.save(original);

        return escalated;
    }

    // ================== 抑制策略 CRUD ==================

    public List<AlertSuppressionConfig> getSuppressionConfigs(UUID workspaceId) {
        return suppressionConfigRepository.findByWorkspaceIdOrderByPriorityAsc(workspaceId);
    }

    @Transactional
    public AlertSuppressionConfig createSuppressionConfig(UUID workspaceId, String name,
            AlertSuppressionConfig.SuppressionType type, String configJson,
            Boolean enabled, Integer priority) {
        AlertSuppressionConfig config = AlertSuppressionConfig.builder()
                .workspaceId(workspaceId)
                .name(name)
                .suppressionType(type)
                .configJson(configJson)
                .enabled(enabled != null ? enabled : true)
                .priority(priority != null ? priority : 100)
                .build();
        return suppressionConfigRepository.save(config);
    }

    @Transactional
    public AlertSuppressionConfig updateSuppressionConfig(UUID id, String name,
            String configJson, Boolean enabled, Integer priority) {
        AlertSuppressionConfig config = suppressionConfigRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("抑制策略不存在: " + id));

        if (name != null) config.setName(name);
        if (configJson != null) config.setConfigJson(configJson);
        if (enabled != null) config.setEnabled(enabled);
        if (priority != null) config.setPriority(priority);

        return suppressionConfigRepository.save(config);
    }

    @Transactional
    public void deleteSuppressionConfig(UUID id) {
        suppressionConfigRepository.deleteById(id);
    }

    // ================== 辅助方法 ==================

    private int getCooldownMinutes(Map<String, Object> configMap, String alertLevel) {
        int defaultMinutes = configMap.containsKey("defaultCooldownMinutes")
                ? ((Number) configMap.get("defaultCooldownMinutes")).intValue() : 60;

        @SuppressWarnings("unchecked")
        Map<String, Object> levelOverrides = (Map<String, Object>) configMap.get("levelOverrides");
        if (levelOverrides != null && alertLevel != null && levelOverrides.containsKey(alertLevel)) {
            return ((Number) levelOverrides.get(alertLevel)).intValue();
        }

        return defaultMinutes;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseConfigJson(String configJson) {
        if (configJson == null || configJson.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.readValue(configJson, Map.class);
        } catch (Exception e) {
            log.error("解析抑制配置JSON失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 抑制判断结果
     */
    public record SuppressionResult(boolean suppressed, String reason, UUID originalAlertId) {}
}
