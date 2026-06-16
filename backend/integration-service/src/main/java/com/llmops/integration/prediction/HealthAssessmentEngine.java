package com.llmops.integration.prediction;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 设备健康度评估引擎
 * 
 * 核心功能：
 * 1. 多维度健康度评分
 * 2. 规则引擎驱动的评估逻辑
 * 3. 异常指标检测
 * 4. 风险预测
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HealthAssessmentEngine {

    /**
     * 评估设备健康度
     *
     * @param equipmentId 设备ID
     * @param metrics 设备指标数据
     * @param ruleConfig 评估规则配置
     * @return 健康度评估结果
     */
    public HealthAssessment assess(UUID equipmentId, EquipmentMetrics metrics, HealthRuleConfig ruleConfig) {
        log.info("[HealthAssessmentEngine] Assessing health for equipment: {}", equipmentId);

        List<HealthAssessment.DimensionScore> dimensionScores = new ArrayList<>();
        List<HealthAssessment.AlertIndicator> alerts = new ArrayList<>();
        double totalWeightedScore = 0.0;

        // 评估各维度
        for (HealthRuleConfig.DimensionConfig dimConfig : ruleConfig.getDimensions()) {
            HealthAssessment.DimensionScore score = assessDimension(dimConfig, metrics, ruleConfig.getThresholds());
            dimensionScores.add(score);
            totalWeightedScore += score.getWeightedScore();

            // 收集告警
            collectAlerts(score, metrics, ruleConfig.getThresholds(), alerts);
        }

        // 计算总分
        int healthScore = (int) Math.round(totalWeightedScore);
        healthScore = Math.max(0, Math.min(100, healthScore));

        // 确定健康等级
        HealthAssessment.HealthLevel healthLevel = HealthAssessment.HealthLevel.fromScore(healthScore);

        // 生成改善建议
        List<String> recommendations = generateRecommendations(healthLevel, dimensionScores, alerts);

        // 风险预测
        HealthAssessment.RiskPrediction riskPrediction = predictRisk(healthScore, metrics, alerts);

        return HealthAssessment.builder()
                .equipmentId(equipmentId)
                .equipmentCode(metrics.getEquipmentCode())
                .equipmentName(metrics.getEquipmentName())
                .healthScore(healthScore)
                .healthLevel(healthLevel)
                .assessedAt(LocalDateTime.now())
                .dimensionScores(dimensionScores)
                .alertIndicators(alerts)
                .recommendations(recommendations)
                .riskPrediction(riskPrediction)
                .build();
    }

    /**
     * 评估单个维度
     */
    private HealthAssessment.DimensionScore assessDimension(
            HealthRuleConfig.DimensionConfig dimConfig,
            EquipmentMetrics metrics,
            List<HealthRuleConfig.IndicatorThreshold> thresholds) {

        int score;
        String status = "NORMAL";
        String details = "";

        switch (dimConfig.getName()) {
            case "RELIABILITY":
                score = assessReliability(metrics, thresholds);
                details = String.format("30天故障%d次, MTBF %.1f小时", 
                        metrics.getFaultCount30Days(), metrics.getMtbf());
                break;
            case "PERFORMANCE":
                score = assessPerformance(metrics, thresholds);
                details = String.format("可用率 %.1f%%, 性能指标 %.1f", 
                        metrics.getAvailability() * 100, metrics.getPerformanceIndex());
                break;
            case "MAINTENANCE":
                score = assessMaintenance(metrics, thresholds);
                details = String.format("MTTR %.1f小时, 维护完成率 %.1f%%", 
                        metrics.getMttr(), metrics.getMaintenanceCompletionRate() * 100);
                break;
            case "AGE":
                score = assessAge(metrics);
                details = String.format("设备年龄 %d 年, 剩余寿命比例 %.1f%%", 
                        metrics.getAgeYears(), metrics.getRemainingLifeRatio() * 100);
                break;
            case "ENVIRONMENT":
                score = assessEnvironment(metrics, thresholds);
                details = String.format("环境温度 %.1f°C, 振动 %.2fmm/s", 
                        metrics.getEnvironmentTemp(), metrics.getVibrationLevel());
                break;
            default:
                score = 70; // 默认分数
                details = "使用默认评分";
        }

        // 确定状态
        if (score < 40) {
            status = "CRITICAL";
        } else if (score < 60) {
            status = "WARNING";
        }

        return HealthAssessment.DimensionScore.builder()
                .dimension(dimConfig.getName())
                .displayName(dimConfig.getDisplayName())
                .score(score)
                .weight(dimConfig.getWeight())
                .weightedScore(score * dimConfig.getWeight())
                .details(details)
                .status(status)
                .build();
    }

    /**
     * 评估可靠性维度
     */
    private int assessReliability(EquipmentMetrics metrics, List<HealthRuleConfig.IndicatorThreshold> thresholds) {
        // 基础分100，每次故障扣分
        int baseScore = 100;
        int faultCount = metrics.getFaultCount30Days();
        
        // 故障次数影响
        int faultDeduction = faultCount * 10;
        
        // MTBF 影响
        double mtbf = metrics.getMtbf();
        int mtbfScore;
        if (mtbf >= 720) { // 30天以上
            mtbfScore = 100;
        } else if (mtbf >= 360) { // 15天以上
            mtbfScore = 80;
        } else if (mtbf >= 168) { // 7天以上
            mtbfScore = 60;
        } else {
            mtbfScore = 40;
        }

        int score = (baseScore - faultDeduction + mtbfScore) / 2;
        return Math.max(0, Math.min(100, score));
    }

    /**
     * 评估性能维度
     */
    private int assessPerformance(EquipmentMetrics metrics, List<HealthRuleConfig.IndicatorThreshold> thresholds) {
        double availability = metrics.getAvailability();
        double performanceIndex = metrics.getPerformanceIndex();

        // 可用率权重60%，性能指标权重40%
        int availabilityScore = (int) (availability * 100);
        int performanceScore = (int) (performanceIndex * 100);

        return (int) (availabilityScore * 0.6 + performanceScore * 0.4);
    }

    /**
     * 评估维护状况维度
     */
    private int assessMaintenance(EquipmentMetrics metrics, List<HealthRuleConfig.IndicatorThreshold> thresholds) {
        double mttr = metrics.getMttr();
        double completionRate = metrics.getMaintenanceCompletionRate();

        // MTTR 评分
        int mttrScore;
        if (mttr <= 2) {
            mttrScore = 100;
        } else if (mttr <= 4) {
            mttrScore = 80;
        } else if (mttr <= 8) {
            mttrScore = 60;
        } else if (mttr <= 24) {
            mttrScore = 40;
        } else {
            mttrScore = 20;
        }

        // 完成率评分
        int completionScore = (int) (completionRate * 100);

        // 综合评分
        return (int) (mttrScore * 0.6 + completionScore * 0.4);
    }

    /**
     * 评估设备年龄维度
     */
    private int assessAge(EquipmentMetrics metrics) {
        int ageYears = metrics.getAgeYears();
        int expectedLifespan = metrics.getExpectedLifespanYears();

        if (expectedLifespan <= 0) {
            expectedLifespan = 15; // 默认寿命15年
        }

        double ageRatio = (double) ageYears / expectedLifespan;

        if (ageRatio < 0.3) {
            return 100;
        } else if (ageRatio < 0.5) {
            return 90;
        } else if (ageRatio < 0.7) {
            return 75;
        } else if (ageRatio < 0.85) {
            return 50;
        } else if (ageRatio < 1.0) {
            return 30;
        } else {
            return 15;
        }
    }

    /**
     * 评估运行环境维度
     */
    private int assessEnvironment(EquipmentMetrics metrics, List<HealthRuleConfig.IndicatorThreshold> thresholds) {
        int score = 100;

        // 温度影响
        double temp = metrics.getEnvironmentTemp();
        if (temp > 45 || temp < 5) {
            score -= 30;
        } else if (temp > 40 || temp < 10) {
            score -= 15;
        }

        // 振动影响
        double vibration = metrics.getVibrationLevel();
        if (vibration > 10) {
            score -= 25;
        } else if (vibration > 7) {
            score -= 15;
        } else if (vibration > 4.5) {
            score -= 5;
        }

        return Math.max(0, score);
    }

    /**
     * 收集告警指标
     */
    private void collectAlerts(
            HealthAssessment.DimensionScore score,
            EquipmentMetrics metrics,
            List<HealthRuleConfig.IndicatorThreshold> thresholds,
            List<HealthAssessment.AlertIndicator> alerts) {

        if ("CRITICAL".equals(score.getStatus()) || "WARNING".equals(score.getStatus())) {
            // 根据维度添加相关告警
            switch (score.getDimension()) {
                case "RELIABILITY":
                    if (metrics.getFaultCount30Days() > 3) {
                        alerts.add(HealthAssessment.AlertIndicator.builder()
                                .name("故障频率")
                                .currentValue(metrics.getFaultCount30Days() + "次/30天")
                                .threshold("≤3次/30天")
                                .level("WARNING")
                                .description("设备故障频率较高")
                                .build());
                    }
                    break;
                case "PERFORMANCE":
                    if (metrics.getAvailability() < 0.9) {
                        alerts.add(HealthAssessment.AlertIndicator.builder()
                                .name("可用率")
                                .currentValue(String.format("%.1f%%", metrics.getAvailability() * 100))
                                .threshold("≥90%")
                                .level("WARNING")
                                .description("设备可用率偏低")
                                .build());
                    }
                    break;
                case "ENVIRONMENT":
                    if (metrics.getVibrationLevel() > 4.5) {
                        alerts.add(HealthAssessment.AlertIndicator.builder()
                                .name("振动值")
                                .currentValue(String.format("%.2f mm/s", metrics.getVibrationLevel()))
                                .threshold("≤4.5 mm/s")
                                .level(metrics.getVibrationLevel() > 7 ? "CRITICAL" : "WARNING")
                                .description("振动值异常")
                                .build());
                    }
                    break;
            }
        }
    }

    /**
     * 生成改善建议
     */
    private List<String> generateRecommendations(
            HealthAssessment.HealthLevel level,
            List<HealthAssessment.DimensionScore> scores,
            List<HealthAssessment.AlertIndicator> alerts) {

        List<String> recommendations = new ArrayList<>();

        // 根据健康等级给出建议
        if (level == HealthAssessment.HealthLevel.CRITICAL) {
            recommendations.add("设备处于危险状态，建议立即安排检修");
            recommendations.add("考虑启动备用设备，避免影响生产");
        } else if (level == HealthAssessment.HealthLevel.POOR) {
            recommendations.add("设备状态较差，建议优先安排维护");
        }

        // 根据维度分数给出建议
        for (HealthAssessment.DimensionScore score : scores) {
            if (score.getScore() < 50) {
                switch (score.getDimension()) {
                    case "RELIABILITY":
                        recommendations.add("可靠性偏低，建议进行根因分析并加强预防性维护");
                        break;
                    case "PERFORMANCE":
                        recommendations.add("性能下降，建议检查设备运行参数和负载情况");
                        break;
                    case "MAINTENANCE":
                        recommendations.add("维护效率待提升，建议优化维护流程和备件管理");
                        break;
                    case "AGE":
                        recommendations.add("设备老化，建议评估更新换代的可行性");
                        break;
                    case "ENVIRONMENT":
                        recommendations.add("运行环境异常，建议改善通风散热或减振措施");
                        break;
                }
            }
        }

        if (recommendations.isEmpty()) {
            recommendations.add("设备运行状态良好，继续保持日常维护");
        }

        return recommendations;
    }

    /**
     * 风险预测
     */
    private HealthAssessment.RiskPrediction predictRisk(
            int healthScore,
            EquipmentMetrics metrics,
            List<HealthAssessment.AlertIndicator> alerts) {

        // 简单的风险预测模型
        double baseRisk = (100 - healthScore) / 100.0;
        
        // 7天风险
        double risk7Days = Math.min(1.0, baseRisk * 0.7);
        
        // 30天风险
        double risk30Days = Math.min(1.0, baseRisk * 1.2);

        // 剩余寿命估算（简化）
        int remainingDays = (int) (healthScore * 3.65); // 粗略估算

        // 置信度
        double confidence = metrics.getDataQuality() > 0.8 ? 0.85 : 0.65;

        return HealthAssessment.RiskPrediction.builder()
                .faultProbability7Days(Math.round(risk7Days * 1000) / 10.0)
                .faultProbability30Days(Math.round(risk30Days * 1000) / 10.0)
                .estimatedRemainingDays(remainingDays)
                .confidence(confidence)
                .build();
    }
}
