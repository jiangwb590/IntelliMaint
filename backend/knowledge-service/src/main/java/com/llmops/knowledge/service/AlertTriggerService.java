package com.llmops.knowledge.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.knowledge.dto.PredictionResultDTO;
import com.llmops.knowledge.entity.AlertRecord;
import com.llmops.knowledge.entity.AlertRule;
import com.llmops.knowledge.entity.Equipment;
import com.llmops.knowledge.entity.PredictionResult;
import com.llmops.knowledge.repository.AlertRecordRepository;
import com.llmops.knowledge.repository.AlertRuleRepository;
import com.llmops.knowledge.repository.EquipmentRepository;
import com.llmops.knowledge.repository.PredictionResultRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 预警触发服务
 * 监控预测结果，根据规则触发预警
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AlertTriggerService {

    private final PredictionResultRepository predictionResultRepository;
    private final AlertRuleRepository alertRuleRepository;
    private final AlertRecordRepository alertRecordRepository;
    private final EquipmentRepository equipmentRepository;
    private final NotificationService notificationService;
    private final AlertSuppressionService alertSuppressionService;
    private final AlertAggregationService alertAggregationService;
    private final ObjectMapper objectMapper;

    /**
     * 处理预测结果，判断是否触发预警
     */
    @Transactional
    public List<AlertRecord> processPrediction(UUID workspaceId, PredictionResult prediction) {
        List<AlertRecord> alerts = new ArrayList<>();

        // 获取适用的预警规则
        List<AlertRule> rules = alertRuleRepository.findApplicableRules(workspaceId, prediction.getEquipmentId());

        for (AlertRule rule : rules) {
            try {
                if (shouldTriggerAlert(prediction, rule)) {
                    // 检查抑制策略
                    AlertSuppressionService.SuppressionResult suppression =
                            alertSuppressionService.shouldSuppress(
                                    workspaceId, prediction.getEquipmentId(),
                                    "PREDICTION", rule.getAlertLevel(), rule.getId());

                    AlertRecord alert = createAlertRecord(workspaceId, prediction, rule);

                    if (suppression.suppressed()) {
                        // 被抑制：标记但保留审计记录
                        alert.setSuppressed(true);
                        alert.setSuppressedReason(suppression.reason());
                        alert.setSuppressedByAlertId(suppression.originalAlertId());
                        alert.setNotificationStatus("suppressed");
                        alert = alertRecordRepository.save(alert);
                        log.info("告警被抑制: alertId={}, reason={}, originalAlertId={}",
                                alert.getId(), suppression.reason(), suppression.originalAlertId());
                    } else {
                        // 未抑制：正常通知 + 聚合
                        alert = alertRecordRepository.save(alert);

                        // 发送通知
                        try {
                            notificationService.sendNotification(alert, rule);
                        } catch (Exception e) {
                            log.error("发送通知失败: alertId={}, error={}", alert.getId(), e.getMessage());
                        }

                        // 聚合到告警组
                        try {
                            alertAggregationService.aggregateAlert(alert);
                        } catch (Exception e) {
                            log.error("告警聚合失败: alertId={}, error={}", alert.getId(), e.getMessage());
                        }
                    }

                    alerts.add(alert);
                }
            } catch (Exception e) {
                log.error("处理预警规则失败: ruleId={}, error={}", rule.getId(), e.getMessage());
            }
        }

        return alerts;
    }

    /**
     * 判断是否应该触发预警
     */
    private boolean shouldTriggerAlert(PredictionResult prediction, AlertRule rule) {
        // 解析规则条件
        Map<String, Object> condition = parseConditionConfig(rule.getConditionConfig());
        if (condition == null || condition.isEmpty()) {
            return false;
        }

        String ruleType = rule.getRuleType();

        switch (ruleType) {
            case "THRESHOLD":
                return checkThresholdCondition(prediction, condition);
            case "PREDICTION":
                return checkPredictionCondition(prediction, condition);
            case "COMPOSITE":
                return checkCompositeCondition(prediction, condition);
            default:
                return false;
        }
    }

    /**
     * 检查阈值条件
     */
    private boolean checkThresholdCondition(PredictionResult prediction, Map<String, Object> condition) {
        // 条件示例: {"field": "faultProbability", "operator": ">=", "value": 70}
        String field = (String) condition.get("field");
        String operator = (String) condition.get("operator");
        Object value = condition.get("value");

        if (field == null || operator == null || value == null) {
            return false;
        }

        Double fieldValue = getFieldValue(prediction, field);
        if (fieldValue == null) {
            return false;
        }

        Double thresholdValue = toDouble(value);
        if (thresholdValue == null) {
            return false;
        }

        return compareValues(fieldValue, operator, thresholdValue);
    }

    /**
     * 检查预测条件
     */
    private boolean checkPredictionCondition(PredictionResult prediction, Map<String, Object> condition) {
        // 条件示例: {"riskLevel": ["high", "critical"], "faultProbability": {">=": 60}}
        boolean triggered = true;

        // 检查风险级别
        if (condition.containsKey("riskLevel")) {
            Object riskLevels = condition.get("riskLevel");
            if (riskLevels instanceof List) {
                @SuppressWarnings("unchecked")
                List<String> levels = (List<String>) riskLevels;
                triggered = levels.contains(prediction.getRiskLevel());
            }
        }

        // 检查故障概率
        if (triggered && condition.containsKey("faultProbability")) {
            Object probCondition = condition.get("faultProbability");
            if (probCondition instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> probMap = (Map<String, Object>) probCondition;
                for (Map.Entry<String, Object> entry : probMap.entrySet()) {
                    Double probValue = prediction.getFaultProbability() != null ? 
                            prediction.getFaultProbability().doubleValue() : 0;
                    Double threshold = toDouble(entry.getValue());
                    if (threshold != null && !compareValues(probValue, entry.getKey(), threshold)) {
                        triggered = false;
                        break;
                    }
                }
            }
        }

        // 检查异常分数
        if (triggered && condition.containsKey("anomalyScore")) {
            Object anomalyCondition = condition.get("anomalyScore");
            if (anomalyCondition instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> anomalyMap = (Map<String, Object>) anomalyCondition;
                for (Map.Entry<String, Object> entry : anomalyMap.entrySet()) {
                    Double anomalyValue = prediction.getAnomalyScore() != null ? 
                            prediction.getAnomalyScore().doubleValue() : 0;
                    Double threshold = toDouble(entry.getValue());
                    if (threshold != null && !compareValues(anomalyValue, entry.getKey(), threshold)) {
                        triggered = false;
                        break;
                    }
                }
            }
        }

        return triggered;
    }

    /**
     * 检查复合条件
     */
    private boolean checkCompositeCondition(PredictionResult prediction, Map<String, Object> condition) {
        // 条件示例: {"logic": "AND", "conditions": [{...}, {...}]}
        String logic = (String) condition.getOrDefault("logic", "AND");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> conditions = (List<Map<String, Object>>) condition.get("conditions");

        if (conditions == null || conditions.isEmpty()) {
            return false;
        }

        if ("AND".equalsIgnoreCase(logic)) {
            return conditions.stream().allMatch(c -> checkPredictionCondition(prediction, c));
        } else if ("OR".equalsIgnoreCase(logic)) {
            return conditions.stream().anyMatch(c -> checkPredictionCondition(prediction, c));
        }

        return false;
    }

    /**
     * 创建预警记录
     */
    private AlertRecord createAlertRecord(UUID workspaceId, PredictionResult prediction, AlertRule rule) {
        Equipment equipment = equipmentRepository.findById(prediction.getEquipmentId()).orElse(null);
        String equipmentName = equipment != null ? equipment.getName() : "";
        String equipmentCode = equipment != null ? equipment.getEquipmentCode() : "";

        // 构建预警标题和消息
        String title = buildAlertTitle(prediction, equipmentName);
        String message = buildAlertMessage(prediction, equipmentName, equipmentCode);

        AlertRecord alert = AlertRecord.builder()
                .workspaceId(workspaceId)
                .ruleId(rule.getId())
                .equipmentId(prediction.getEquipmentId())
                .alertLevel(rule.getAlertLevel())
                .alertType("PREDICTION")
                .title(title)
                .message(message)
                .predictionResultId(prediction.getId())
                .notificationStatus("pending")
                .acknowledged(false)
                .suppressed(false)
                .build();

        return alert;
    }

    /**
     * 构建预警标题
     */
    private String buildAlertTitle(PredictionResult prediction, String equipmentName) {
        String riskLevel = prediction.getRiskLevel();
        String faultType = prediction.getPredictedFaultType();
        
        String levelText = switch (riskLevel) {
            case "critical" -> "紧急";
            case "high" -> "严重";
            case "medium" -> "警告";
            default -> "提示";
        };

        return String.format("【%s】%s - %s", levelText, equipmentName, faultType != null ? faultType : "故障预警");
    }

    /**
     * 构建预警消息
     */
    private String buildAlertMessage(PredictionResult prediction, String equipmentName, String equipmentCode) {
        StringBuilder sb = new StringBuilder();
        sb.append("设备: ").append(equipmentName).append(" (").append(equipmentCode).append(")\n");
        
        if (prediction.getFaultProbability() != null) {
            sb.append("故障概率: ").append(prediction.getFaultProbability()).append("%\n");
        }
        
        if (prediction.getRiskLevel() != null) {
            sb.append("风险级别: ").append(getRiskLevelText(prediction.getRiskLevel())).append("\n");
        }
        
        if (prediction.getPredictedFaultType() != null) {
            sb.append("预测故障: ").append(prediction.getPredictedFaultType()).append("\n");
        }
        
        if (prediction.getRemainingLifeHours() != null) {
            int days = prediction.getRemainingLifeHours() / 24;
            sb.append("预计剩余寿命: ").append(days).append("天\n");
        }

        // 添加影响因素
        if (prediction.getFactors() != null) {
            sb.append("\n影响因素:\n").append(prediction.getFactors());
        }

        return sb.toString();
    }

    private String getRiskLevelText(String riskLevel) {
        return switch (riskLevel) {
            case "critical" -> "紧急";
            case "high" -> "高";
            case "medium" -> "中";
            case "low" -> "低";
            default -> riskLevel;
        };
    }

    /**
     * 定时任务：扫描高风险预测结果并触发预警
     */
    @Scheduled(fixedRate = 300000) // 每5分钟执行
    public void scanAndTriggerAlerts() {
        log.debug("开始扫描预测结果触发预警...");
        
        // 查询最近1小时的高风险预测
        LocalDateTime since = LocalDateTime.now().minusHours(1);
        // TODO: 实现查询所有workspace的高风险预测
        
        log.debug("预警扫描完成");
    }

    // 辅助方法

    private Double getFieldValue(PredictionResult prediction, String field) {
        return switch (field) {
            case "faultProbability" -> prediction.getFaultProbability() != null ? 
                    prediction.getFaultProbability().doubleValue() : null;
            case "anomalyScore" -> prediction.getAnomalyScore() != null ? 
                    prediction.getAnomalyScore().doubleValue() : null;
            case "confidence" -> prediction.getConfidence() != null ? 
                    prediction.getConfidence().doubleValue() : null;
            case "remainingLifeHours" -> prediction.getRemainingLifeHours() != null ? 
                    prediction.getRemainingLifeHours().doubleValue() : null;
            default -> null;
        };
    }

    private Double toDouble(Object value) {
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        if (value instanceof String) {
            try {
                return Double.parseDouble((String) value);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private boolean compareValues(Double fieldValue, String operator, Double threshold) {
        return switch (operator) {
            case ">" -> fieldValue > threshold;
            case ">=" -> fieldValue >= threshold;
            case "<" -> fieldValue < threshold;
            case "<=" -> fieldValue <= threshold;
            case "==" -> Math.abs(fieldValue - threshold) < 0.001;
            case "!=" -> Math.abs(fieldValue - threshold) >= 0.001;
            default -> false;
        };
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseConditionConfig(String config) {
        if (config == null || config.isEmpty()) {
            return new HashMap<>();
        }
        try {
            return objectMapper.readValue(config, Map.class);
        } catch (Exception e) {
            log.error("解析条件配置失败: {}", e.getMessage());
            return new HashMap<>();
        }
    }
}