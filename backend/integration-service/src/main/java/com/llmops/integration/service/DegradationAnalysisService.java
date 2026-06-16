package com.llmops.integration.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.integration.prediction.HealthAssessment;
import com.llmops.integration.prediction.HealthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 退化轨迹分析服务
 * 核心计算引擎：阶段判定 + 速率计算 + RUL投影 + 事件收集
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DegradationAnalysisService {

    private final HealthService healthService;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    // ================== 阶段判定 ==================

    /**
     * 综合判定退化阶段
     * 综合分 = healthScore×0.5 + (100-faultProbability)×0.3 + (100-anomalyScore)×0.2
     */
    public String determineDegradationPhase(Integer healthScore, BigDecimal faultProbability, BigDecimal anomalyScore) {
        double hs = healthScore != null ? healthScore : 50;
        double fp = faultProbability != null ? faultProbability.doubleValue() : 30;
        double as_ = anomalyScore != null ? anomalyScore.doubleValue() : 30;

        double composite = hs * 0.5 + (100 - fp) * 0.3 + (100 - as_) * 0.2;

        if (composite >= 85) return "NORMAL";
        if (composite >= 68) return "MILD_DEGRADATION";
        if (composite >= 48) return "MODERATE_DEGRADATION";
        if (composite >= 25) return "SEVERE_DEGRADATION";
        return "FAULT";
    }

    public String getPhaseLabel(String phase) {
        return switch (phase) {
            case "NORMAL" -> "正常";
            case "MILD_DEGRADATION" -> "轻微退化";
            case "MODERATE_DEGRADATION" -> "中度退化";
            case "SEVERE_DEGRADATION" -> "严重退化";
            case "FAULT" -> "故障";
            default -> phase;
        };
    }

    // ================== 退化速率计算 ==================

    /**
     * 计算退化速率（分数/天）
     * 使用EWMA平滑后的线性回归斜率
     */
    public BigDecimal calculateDegradationRate(UUID equipmentId, int windowDays) {
        LocalDateTime end = LocalDateTime.now();
        LocalDateTime start = end.minusDays(windowDays);

        // 从 degradation_snapshot 获取历史健康分数
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT snapshot_time, health_score FROM degradation_snapshot " +
                        "WHERE equipment_id = ? AND snapshot_time BETWEEN ? AND ? " +
                        "ORDER BY snapshot_time ASC",
                equipmentId, start, end);

        if (rows.size() < 2) {
            return BigDecimal.ZERO;
        }

        // 提取时间序列
        List<Double> scores = new ArrayList<>();
        List<Double> timeDays = new ArrayList<>();
        LocalDateTime baseTime = (LocalDateTime) rows.get(0).get("snapshot_time");

        for (Map<String, Object> row : rows) {
            Number score = (Number) row.get("health_score");
            LocalDateTime time = (LocalDateTime) row.get("snapshot_time");
            if (score != null && time != null) {
                scores.add(score.doubleValue());
                timeDays.add((double) ChronoUnit.MINUTES.between(baseTime, time) / 1440.0);
            }
        }

        if (scores.size() < 2) {
            return BigDecimal.ZERO;
        }

        // EWMA 平滑
        List<Double> smoothed = ewmaSmooth(scores, 0.3);

        // 线性回归
        double slope = linearRegressionSlope(timeDays, smoothed);
        // 指数加权近期的斜率
        double weightedSlope = recentWeightedSlope(timeDays, smoothed, windowDays);

        return BigDecimal.valueOf(weightedSlope).setScale(4, RoundingMode.HALF_UP);
    }

    // ================== RUL投影 ==================

    /**
     * 预测剩余寿命
     * 基于当前退化速率外推到healthScore=0
     */
    public RULProjection projectRUL(Integer currentHealthScore, BigDecimal degradationRate, double historyStd) {
        if (currentHealthScore == null || currentHealthScore <= 0) {
            return new RULProjection(0, 0, 0, 0.0);
        }

        double rate = degradationRate != null ? degradationRate.doubleValue() : 0;

        if (rate >= 0) {
            // 退化速率为0或正(恢复中)，RUL使用保守估计
            return new RULProjection(8760, 4320, 8760, 0.3);
        }

        // 外推到 healthScore=0 的天数
        double daysToZero = currentHealthScore / Math.abs(rate);
        int estimatedHours = (int) (daysToZero * 24);

        // 置信区间
        double stdDays = historyStd > 0 ? historyStd : Math.abs(rate) * 0.5;
        int lowerHours = Math.max(0, (int) ((daysToZero - 1.96 * stdDays * Math.sqrt(Math.max(1, daysToZero / 7)))) * 24);
        int upperHours = (int) ((daysToZero + 1.96 * stdDays * Math.sqrt(Math.max(1, daysToZero / 7)))) * 24;
        upperHours = Math.min(upperHours, 87600); // 上限10年

        // 置信度
        double confidence = Math.max(0.1, Math.min(0.95, 1.0 - (stdDays / Math.max(1, Math.abs(daysToZero)))));

        return new RULProjection(estimatedHours, lowerHours, upperHours, confidence);
    }

    public record RULProjection(int estimatedHours, int lowerHours, int upperHours, double confidence) {}

    // ================== 事件收集 ==================

    /**
     * 收集设备关键事件
     */
    public List<Map<String, Object>> collectEvents(UUID equipmentId, LocalDateTime start, LocalDateTime end) {
        List<Map<String, Object>> events = new ArrayList<>();

        try {
            // 告警事件
            List<Map<String, Object>> alerts = jdbcTemplate.queryForList(
                    "SELECT id, created_at, alert_level, title, 'ALERT' as event_type FROM alert_record " +
                            "WHERE equipment_id = ? AND created_at BETWEEN ? AND ? AND suppressed = false " +
                            "ORDER BY created_at",
                    equipmentId, start, end);
            events.addAll(alerts);
        } catch (Exception e) {
            log.debug("查询告警事件失败: {}", e.getMessage());
        }

        try {
            // 维护事件
            List<Map<String, Object>> maintenance = jdbcTemplate.queryForList(
                    "SELECT id, created_at, 'info' as alert_level, title, 'MAINTENANCE' as event_type FROM maintenance_record " +
                            "WHERE equipment_id = ? AND created_at BETWEEN ? AND ? " +
                            "ORDER BY created_at",
                    equipmentId, start, end);
            events.addAll(maintenance);
        } catch (Exception e) {
            log.debug("查询维护事件失败: {}", e.getMessage());
        }

        try {
            // 故障事件
            List<Map<String, Object>> faults = jdbcTemplate.queryForList(
                    "SELECT id, created_at, 'critical' as alert_level, title, 'FAULT' as event_type FROM fault_case " +
                            "WHERE equipment_id = ? AND created_at BETWEEN ? AND ? " +
                            "ORDER BY created_at",
                    equipmentId, start, end);
            events.addAll(faults);
        } catch (Exception e) {
            log.debug("查询故障事件失败: {}", e.getMessage());
        }

        // 按时间排序
        events.sort((a, b) -> {
            LocalDateTime ta = (LocalDateTime) a.get("created_at");
            LocalDateTime tb = (LocalDateTime) b.get("created_at");
            return ta.compareTo(tb);
        });

        return events;
    }

    // ================== 快照捕获 ==================

    /**
     * 捕获设备退化快照
     */
    @Transactional
    public Map<String, Object> captureSnapshot(UUID equipmentId) {
        log.debug("捕获退化快照: equipmentId={}", equipmentId);

        // 获取健康评估
        HealthAssessment assessment = null;
        try {
            assessment = healthService.assessHealth(equipmentId);
        } catch (Exception e) {
            log.warn("健康评估失败: {}", e.getMessage());
        }

        // 获取最新预测
        Map<String, Object> prediction = null;
        try {
            prediction = jdbcTemplate.queryForMap(
                    "SELECT fault_probability, anomaly_score, remaining_life_hours FROM prediction_result " +
                            "WHERE equipment_id = ? ORDER BY created_at DESC LIMIT 1",
                    equipmentId);
        } catch (Exception e) {
            log.debug("查询预测结果失败: {}", e.getMessage());
        }

        Integer healthScore = assessment != null ? assessment.getHealthScore() : null;
        BigDecimal faultProbability = prediction != null && prediction.get("fault_probability") != null
                ? new BigDecimal(prediction.get("fault_probability").toString()) : null;
        BigDecimal anomalyScore = prediction != null && prediction.get("anomaly_score") != null
                ? new BigDecimal(prediction.get("anomaly_score").toString()) : null;
        Integer remainingLifeHours = prediction != null && prediction.get("remaining_life_hours") != null
                ? ((Number) prediction.get("remaining_life_hours")).intValue() : null;

        // 判定退化阶段
        String phase = determineDegradationPhase(healthScore, faultProbability, anomalyScore);

        // 计算退化速率
        BigDecimal degradationRate = calculateDegradationRate(equipmentId, 14);

        // RUL投影
        double rateStd = calculateRateStd(equipmentId, 14);
        RULProjection rul = projectRUL(healthScore, degradationRate, rateStd);

        // 确定工作空间
        UUID workspaceId = null;
        try {
            Map<String, Object> equip = jdbcTemplate.queryForMap(
                    "SELECT workspace_id FROM equipment WHERE id = ?", equipmentId);
            workspaceId = UUID.fromString(equip.get("workspace_id").toString());
        } catch (Exception e) {
            log.warn("查询设备工作空间失败: {}", e.getMessage());
        }

        // 查找主导传感器
        String dominantSensorType = findDominantSensor(equipmentId);
        String dominantSensorTrend = findSensorTrend(equipmentId, dominantSensorType);

        // 构建快照
        String dimensionScoresJson = null;
        if (assessment != null && assessment.getDimensionScores() != null) {
            try {
                dimensionScoresJson = objectMapper.writeValueAsString(assessment.getDimensionScores());
            } catch (Exception e) {
                log.debug("序列化维度评分失败");
            }
        }

        // 持久化快照
        try {
            jdbcTemplate.update(
                    "INSERT INTO degradation_snapshot (id, workspace_id, equipment_id, snapshot_time, " +
                            "health_score, fault_probability, anomaly_score, degradation_phase, degradation_rate, " +
                            "remaining_useful_life_hours, rul_confidence_lower, rul_confidence_upper, " +
                            "dimension_scores, dominant_sensor_type, dominant_sensor_trend, model_version, created_at) " +
                            "VALUES (gen_random_uuid(), ?, ?, NOW(), ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'v1', NOW())",
                    workspaceId, equipmentId, healthScore, faultProbability, anomalyScore,
                    phase, degradationRate, remainingLifeHours,
                    rul.lowerHours(), rul.upperHours(),
                    dimensionScoresJson, dominantSensorType, dominantSensorTrend);
        } catch (Exception e) {
            log.error("保存退化快照失败: {}", e.getMessage());
        }

        // 检测阶段变化→生成事件
        detectPhaseChange(equipmentId, workspaceId, phase, healthScore);

        // 返回快照数据
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("equipmentId", equipmentId.toString());
        result.put("phase", phase);
        result.put("phaseLabel", getPhaseLabel(phase));
        result.put("healthScore", healthScore);
        result.put("faultProbability", faultProbability);
        result.put("anomalyScore", anomalyScore);
        result.put("degradationRate", degradationRate);
        result.put("remainingUsefulLifeHours", remainingLifeHours);
        result.put("rulConfidenceLower", rul.lowerHours());
        result.put("rulConfidenceUpper", rul.upperHours());
        result.put("dominantSensorType", dominantSensorType);
        result.put("dominantSensorTrend", dominantSensorTrend);

        return result;
    }

    // ================== 定时快照 ==================

    @Scheduled(fixedRate = 3600000) // 每小时
    public void scheduledSnapshotCapture() {
        log.debug("定时退化快照捕获...");

        try {
            // 查询所有运行中的设备
            List<Map<String, Object>> equipments = jdbcTemplate.queryForList(
                    "SELECT id FROM equipment WHERE status IN ('normal', 'running')");

            for (Map<String, Object> eq : equipments) {
                try {
                    UUID equipmentId = UUID.fromString(eq.get("id").toString());
                    captureSnapshot(equipmentId);
                } catch (Exception e) {
                    log.debug("设备快照失败: {}", e.getMessage());
                }
            }
        } catch (Exception e) {
            log.error("定时快照任务失败: {}", e.getMessage());
        }

        log.debug("定时退化快照捕获完成");
    }

    // ================== 辅助方法 ==================

    private List<Double> ewmaSmooth(List<Double> data, double alpha) {
        List<Double> result = new ArrayList<>();
        if (data.isEmpty()) return result;

        result.add(data.get(0));
        for (int i = 1; i < data.size(); i++) {
            double smoothed = alpha * data.get(i) + (1 - alpha) * result.get(i - 1);
            result.add(smoothed);
        }
        return result;
    }

    private double linearRegressionSlope(List<Double> x, List<Double> y) {
        int n = Math.min(x.size(), y.size());
        if (n < 2) return 0;

        double sumX = 0, sumY = 0, sumXY = 0, sumX2 = 0;
        for (int i = 0; i < n; i++) {
            sumX += x.get(i);
            sumY += y.get(i);
            sumXY += x.get(i) * y.get(i);
            sumX2 += x.get(i) * x.get(i);
        }

        double denominator = n * sumX2 - sumX * sumX;
        if (Math.abs(denominator) < 1e-10) return 0;

        return (n * sumXY - sumX * sumY) / denominator;
    }

    private double recentWeightedSlope(List<Double> x, List<Double> y, int windowDays) {
        int n = Math.min(x.size(), y.size());
        if (n < 2) return 0;

        // 指数加权：近期数据权重更高
        double lambda = 0.1;
        double sumW = 0, sumWX = 0, sumWY = 0, sumWXY = 0, sumWX2 = 0;

        for (int i = 0; i < n; i++) {
            double w = Math.exp(-lambda * (n - 1 - i));
            sumW += w;
            sumWX += w * x.get(i);
            sumWY += w * y.get(i);
            sumWXY += w * x.get(i) * y.get(i);
            sumWX2 += w * x.get(i) * x.get(i);
        }

        double denominator = sumW * sumWX2 - sumWX * sumWX;
        if (Math.abs(denominator) < 1e-10) return 0;

        return (sumW * sumWXY - sumWX * sumWY) / denominator;
    }

    private double calculateRateStd(UUID equipmentId, int windowDays) {
        LocalDateTime end = LocalDateTime.now();
        LocalDateTime start = end.minusDays(windowDays);

        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT degradation_rate FROM degradation_snapshot " +
                            "WHERE equipment_id = ? AND snapshot_time BETWEEN ? AND ? " +
                            "AND degradation_rate IS NOT NULL ORDER BY snapshot_time ASC",
                    equipmentId, start, end);

            if (rows.size() < 2) return 1.0;

            List<Double> rates = rows.stream()
                    .map(r -> ((Number) r.get("degradation_rate")).doubleValue())
                    .collect(Collectors.toList());

            double mean = rates.stream().mapToDouble(Double::doubleValue).average().orElse(0);
            double variance = rates.stream()
                    .mapToDouble(r -> Math.pow(r - mean, 2))
                    .average().orElse(1.0);

            return Math.sqrt(variance);
        } catch (Exception e) {
            return 1.0;
        }
    }

    private String findDominantSensor(UUID equipmentId) {
        try {
            List<Map<String, Object>> result = jdbcTemplate.queryForList(
                    "SELECT sensor_type, COUNT(*) as cnt FROM sensor_data " +
                            "WHERE equipment_id = ? AND is_abnormal = true " +
                            "AND timestamp > NOW() - INTERVAL '7 days' " +
                            "GROUP BY sensor_type ORDER BY cnt DESC LIMIT 1",
                    equipmentId);
            if (!result.isEmpty()) {
                return (String) result.get(0).get("sensor_type");
            }
        } catch (Exception e) {
            log.debug("查找主导传感器失败: {}", e.getMessage());
        }
        return null;
    }

    private String findSensorTrend(UUID equipmentId, String sensorType) {
        if (sensorType == null) return null;
        try {
            List<Map<String, Object>> result = jdbcTemplate.queryForList(
                    "SELECT value FROM sensor_data " +
                            "WHERE equipment_id = ? AND sensor_type = ? " +
                            "AND timestamp > NOW() - INTERVAL '24 hours' " +
                            "ORDER BY timestamp ASC LIMIT 100",
                    equipmentId, sensorType);
            if (result.size() < 5) return "stable";

            List<Double> values = result.stream()
                    .map(r -> ((Number) r.get("value")).doubleValue())
                    .collect(Collectors.toList());
            double firstHalf = values.subList(0, values.size() / 2).stream().mapToDouble(Double::doubleValue).average().orElse(0);
            double secondHalf = values.subList(values.size() / 2, values.size()).stream().mapToDouble(Double::doubleValue).average().orElse(0);

            double change = (secondHalf - firstHalf) / Math.max(Math.abs(firstHalf), 1) * 100;
            if (change > 5) return "rising";
            if (change < -5) return "falling";
            return "stable";
        } catch (Exception e) {
            return "stable";
        }
    }

    private void detectPhaseChange(UUID equipmentId, UUID workspaceId, String currentPhase, Integer healthScore) {
        try {
            // 获取上一次快照的阶段
            List<Map<String, Object>> lastSnapshot = jdbcTemplate.queryForList(
                    "SELECT degradation_phase FROM degradation_snapshot " +
                            "WHERE equipment_id = ? ORDER BY snapshot_time DESC LIMIT 1 OFFSET 1",
                    equipmentId);

            if (!lastSnapshot.isEmpty()) {
                String previousPhase = (String) lastSnapshot.get(0).get("degradation_phase");
                if (!currentPhase.equals(previousPhase)) {
                    // 生成阶段变化事件
                    jdbcTemplate.update(
                            "INSERT INTO degradation_event (id, workspace_id, equipment_id, event_type, " +
                                    "event_time, title, description, severity, health_score_at_event, created_at) " +
                                    "VALUES (gen_random_uuid(), ?, ?, 'PHASE_CHANGE', NOW(), ?, ?, ?, ?, NOW())",
                            workspaceId, equipmentId,
                            "阶段变化: " + getPhaseLabel(previousPhase) + " → " + getPhaseLabel(currentPhase),
                            "设备退化阶段从 " + getPhaseLabel(previousPhase) + " 变为 " + getPhaseLabel(currentPhase),
                            isCriticalPhase(currentPhase) ? "critical" : "warning",
                            healthScore);
                }
            }
        } catch (Exception e) {
            log.debug("检测阶段变化失败: {}", e.getMessage());
        }
    }

    private boolean isCriticalPhase(String phase) {
        return "SEVERE_DEGRADATION".equals(phase) || "FAULT".equals(phase);
    }
}
