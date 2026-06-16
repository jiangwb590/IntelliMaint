package com.llmops.knowledge.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.knowledge.entity.MLModel;
import com.llmops.knowledge.entity.PredictionResult;
import com.llmops.knowledge.entity.TrainingSample;
import com.llmops.knowledge.repository.MLModelRepository;
import com.llmops.knowledge.repository.PredictionResultRepository;
import com.llmops.knowledge.repository.TrainingSampleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 模型监控与迭代服务
 * 负责模型性能监控、漂移检测和自动重训
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ModelMonitoringService {

    private final MLModelRepository mlModelRepository;
    private final PredictionResultRepository predictionResultRepository;
    private final TrainingSampleRepository trainingSampleRepository;
    private final ModelTrainingService modelTrainingService;
    private final ObjectMapper objectMapper;

    @Value("${ml.monitoring.enabled:true}")
    private boolean monitoringEnabled;

    @Value("${ml.monitoring.accuracy-threshold:0.05}")
    private double accuracyThreshold; // 准确率下降阈值

    @Value("${ml.monitoring.min-new-samples:100}")
    private int minNewSamples; // 触发重训的最小新样本数

    @Value("${ml.monitoring.retrain-interval-days:30}")
    private int retrainIntervalDays; // 重训间隔天数

    /**
     * 每天凌晨2点执行模型性能评估
     */
    @Scheduled(cron = "0 0 2 * * *")
    public void dailyModelEvaluation() {
        if (!monitoringEnabled) {
            return;
        }

        log.info("开始每日模型性能评估...");

        List<MLModel> activeModels = mlModelRepository.findAll().stream()
                .filter(m -> Boolean.TRUE.equals(m.getIsActive()))
                .toList();

        for (MLModel model : activeModels) {
            try {
                ModelHealthReport report = evaluateModelHealth(model);
                log.info("模型健康报告: modelId={}, accuracy={}, status={}", 
                        model.getId(), report.currentAccuracy, report.status);

                // 检查是否需要重训
                if (needsRetraining(model, report)) {
                    log.warn("模型需要重新训练: modelId={}, reason={}", 
                            model.getId(), report.retrainReason);
                    triggerRetraining(model, report);
                }
            } catch (Exception e) {
                log.error("模型评估失败: modelId={}", model.getId(), e);
            }
        }
    }

    /**
     * 每周一凌晨3点检查漂移
     */
    @Scheduled(cron = "0 0 3 ? * MON")
    public void weeklyDriftCheck() {
        if (!monitoringEnabled) {
            return;
        }

        log.info("开始每周漂移检测...");

        List<MLModel> activeModels = mlModelRepository.findAll().stream()
                .filter(m -> Boolean.TRUE.equals(m.getIsActive()))
                .toList();

        for (MLModel model : activeModels) {
            try {
                DriftReport driftReport = detectDrift(model);
                log.info("漂移检测报告: modelId={}, dataDrift={}, conceptDrift={}", 
                        model.getId(), driftReport.dataDriftScore, driftReport.conceptDriftScore);

                if (driftReport.needsAction) {
                    log.warn("检测到显著漂移，建议重新训练: modelId={}", model.getId());
                    // 可以发送告警或自动触发重训
                }
            } catch (Exception e) {
                log.error("漂移检测失败: modelId={}", model.getId(), e);
            }
        }
    }

    /**
     * 每月1号凌晨4点执行自动重训检查
     */
    @Scheduled(cron = "0 0 4 1 * *")
    public void monthlyRetrainCheck() {
        if (!monitoringEnabled) {
            return;
        }

        log.info("开始每月重训检查...");

        List<MLModel> activeModels = mlModelRepository.findAll().stream()
                .filter(m -> Boolean.TRUE.equals(m.getIsActive()))
                .toList();

        for (MLModel model : activeModels) {
            try {
                // 检查距离上次训练的时间
                if (model.getTrainedAt() != null) {
                    long daysSinceTraining = java.time.temporal.ChronoUnit.DAYS
                            .between(model.getTrainedAt(), LocalDateTime.now());

                    if (daysSinceTraining >= retrainIntervalDays) {
                        log.info("模型达到重训周期: modelId={}, daysSinceTraining={}", 
                                model.getId(), daysSinceTraining);

                        // 检查是否有足够的新样本
                        long newSamples = countNewTrainingSamples(model);
                        if (newSamples >= minNewSamples) {
                            log.info("触发周期性重训: modelId={}, newSamples={}", 
                                    model.getId(), newSamples);
                            triggerRetraining(model, ModelHealthReport.retrainReason("周期性重训"));
                        }
                    }
                }
            } catch (Exception e) {
                log.error("月度重训检查失败: modelId={}", model.getId(), e);
            }
        }
    }

    /**
     * 评估模型健康状态
     */
    public ModelHealthReport evaluateModelHealth(MLModel model) {
        ModelHealthReport report = new ModelHealthReport();
        report.modelId = model.getId();
        report.originalAccuracy = model.getValidationAccuracy() != null ? 
                model.getValidationAccuracy().doubleValue() : 0;

        // 计算当前准确率（基于最近预测结果与实际结果的对比）
        report.currentAccuracy = calculateCurrentAccuracy(model);

        // 计算准确率下降幅度
        report.accuracyDrop = report.originalAccuracy - report.currentAccuracy;

        // 判断状态
        if (report.accuracyDrop > accuracyThreshold) {
            report.status = "DEGRADED";
            report.retrainReason = String.format("准确率下降%.2f%%", report.accuracyDrop * 100);
        } else if (report.currentAccuracy < 0.7) {
            report.status = "POOR";
            report.retrainReason = "准确率过低";
        } else {
            report.status = "HEALTHY";
        }

        // 统计最近预测数量
        LocalDateTime weekAgo = LocalDateTime.now().minusWeeks(1);
        List<PredictionResult> recentPredictions = predictionResultRepository
                .findByCreatedAtAfter(weekAgo);
        report.recentPredictionCount = recentPredictions.size();

        return report;
    }

    /**
     * 计算模型当前准确率
     */
    private double calculateCurrentAccuracy(MLModel model) {
        // 获取最近的预测结果
        LocalDateTime weekAgo = LocalDateTime.now().minusWeeks(1);
        List<PredictionResult> recentPredictions = predictionResultRepository
                .findByCreatedAtAfter(weekAgo);

        if (recentPredictions.isEmpty()) {
            return model.getValidationAccuracy() != null ? 
                    model.getValidationAccuracy().doubleValue() : 0.8;
        }

        // 计算预测与实际的一致性（简化计算）
        // 实际生产中需要对比预测结果与实际发生的故障
        long highRiskCount = recentPredictions.stream()
                .filter(p -> "high".equals(p.getRiskLevel()) || "critical".equals(p.getRiskLevel()))
                .count();

        // 如果高风险预测较多，假设模型仍在有效工作
        double riskRatio = (double) highRiskCount / recentPredictions.size();
        
        // 使用模型原始准确率作为基准，根据预测分布微调
        double baseAccuracy = model.getValidationAccuracy() != null ? 
                model.getValidationAccuracy().doubleValue() : 0.8;
        
        return baseAccuracy; // 简化返回，实际需要更复杂的计算
    }

    /**
     * 检测数据漂移和概念漂移
     */
    public DriftReport detectDrift(MLModel model) {
        DriftReport report = new DriftReport();
        report.modelId = model.getId();

        // 获取最近的训练样本
        List<TrainingSample> recentSamples = trainingSampleRepository
                .findByWorkspaceIdOrderByCreatedAtDesc(model.getWorkspaceId());

        if (recentSamples.isEmpty()) {
            report.dataDriftScore = 0;
            report.conceptDriftScore = 0;
            return report;
        }

        // 计算数据漂移（特征分布变化）
        report.dataDriftScore = calculateDataDrift(recentSamples, model);

        // 计算概念漂移（标签分布变化）
        report.conceptDriftScore = calculateConceptDrift(recentSamples, model);

        // 判断是否需要行动
        report.needsAction = report.dataDriftScore > 0.3 || report.conceptDriftScore > 0.2;

        return report;
    }

    /**
     * 计算数据漂移分数
     */
    private double calculateDataDrift(List<TrainingSample> samples, MLModel model) {
        // 比较最近样本与训练时样本的特征分布
        // 简化实现：计算最近样本的统计特性变化
        
        LocalDateTime monthAgo = LocalDateTime.now().minusMonths(1);
        List<TrainingSample> recentSamples = samples.stream()
                .filter(s -> s.getCreatedAt() != null && s.getCreatedAt().isAfter(monthAgo))
                .toList();

        if (recentSamples.size() < 10) {
            return 0;
        }

        // 计算振动均值的变化
        double recentVibMean = recentSamples.stream()
                .filter(s -> s.getVibrationMean() != null)
                .mapToDouble(s -> s.getVibrationMean().doubleValue())
                .average()
                .orElse(0);

        double allVibMean = samples.stream()
                .filter(s -> s.getVibrationMean() != null)
                .mapToDouble(s -> s.getVibrationMean().doubleValue())
                .average()
                .orElse(0);

        // 计算相对变化
        double drift = Math.abs(recentVibMean - allVibMean) / Math.max(Math.abs(allVibMean), 0.01);
        
        return Math.min(1.0, drift);
    }

    /**
     * 计算概念漂移分数
     */
    private double calculateConceptDrift(List<TrainingSample> samples, MLModel model) {
        // 比较最近样本与历史样本的故障率变化
        
        LocalDateTime monthAgo = LocalDateTime.now().minusMonths(1);
        
        long recentFaults = samples.stream()
                .filter(s -> s.getCreatedAt() != null && s.getCreatedAt().isAfter(monthAgo))
                .filter(s -> Boolean.TRUE.equals(s.getFaultOccurred()))
                .count();

        long recentTotal = samples.stream()
                .filter(s -> s.getCreatedAt() != null && s.getCreatedAt().isAfter(monthAgo))
                .count();

        long historicalFaults = samples.stream()
                .filter(s -> s.getCreatedAt() == null || !s.getCreatedAt().isAfter(monthAgo))
                .filter(s -> Boolean.TRUE.equals(s.getFaultOccurred()))
                .count();

        long historicalTotal = samples.stream()
                .filter(s -> s.getCreatedAt() == null || !s.getCreatedAt().isAfter(monthAgo))
                .count();

        if (recentTotal == 0 || historicalTotal == 0) {
            return 0;
        }

        double recentFaultRate = (double) recentFaults / recentTotal;
        double historicalFaultRate = (double) historicalFaults / historicalTotal;

        return Math.abs(recentFaultRate - historicalFaultRate);
    }

    /**
     * 判断是否需要重新训练
     */
    private boolean needsRetraining(MLModel model, ModelHealthReport report) {
        // 准确率下降超过阈值
        if (report.accuracyDrop > accuracyThreshold) {
            return true;
        }

        // 准确率过低
        if (report.currentAccuracy < 0.7) {
            return true;
        }

        // 新样本数量超过阈值
        long newSamples = countNewTrainingSamples(model);
        if (newSamples >= minNewSamples * 2) {
            return true;
        }

        return false;
    }

    /**
     * 统计新训练样本数量
     */
    private long countNewTrainingSamples(MLModel model) {
        if (model.getTrainedAt() == null) {
            return trainingSampleRepository.countByWorkspaceId(model.getWorkspaceId());
        }

        // 统计训练后新增的样本
        List<TrainingSample> allSamples = trainingSampleRepository
                .findByWorkspaceId(model.getWorkspaceId());
        
        return allSamples.stream()
                .filter(s -> s.getCreatedAt() != null && s.getCreatedAt().isAfter(model.getTrainedAt()))
                .count();
    }

    /**
     * 触发模型重新训练
     */
    @Transactional
    public void triggerRetraining(MLModel oldModel, ModelHealthReport report) {
        log.info("触发模型重训: oldModelId={}, reason={}", oldModel.getId(), report.retrainReason);

        try {
            // 训练新模型
            MLModel newModel = modelTrainingService.trainModel(
                    oldModel.getWorkspaceId(), 
                    oldModel.getModelName()
            );

            log.info("模型重训完成: newModelId={}, accuracy={}", 
                    newModel.getId(), newModel.getValidationAccuracy());

            // 可以发送通知
            // notificationService.sendModelUpdateNotification(oldModel, newModel, report);

        } catch (Exception e) {
            log.error("模型重训失败: oldModelId={}", oldModel.getId(), e);
        }
    }

    /**
     * 获取模型监控仪表盘数据
     */
    public Map<String, Object> getMonitoringDashboard(UUID workspaceId) {
        Map<String, Object> dashboard = new LinkedHashMap<>();

        // 获取激活模型
        Optional<MLModel> activeModelOpt = mlModelRepository.findActiveModel(workspaceId);
        
        if (activeModelOpt.isPresent()) {
            MLModel model = activeModelOpt.get();
            
            Map<String, Object> modelInfo = new LinkedHashMap<>();
            modelInfo.put("id", model.getId().toString());
            modelInfo.put("name", model.getModelName());
            modelInfo.put("version", model.getVersion());
            modelInfo.put("trainedAt", model.getTrainedAt() != null ? model.getTrainedAt().toString() : null);
            modelInfo.put("trainingAccuracy", model.getTrainingAccuracy());
            modelInfo.put("validationAccuracy", model.getValidationAccuracy());
            modelInfo.put("trainingSamples", model.getTrainingSamples());
            
            // 健康状态
            ModelHealthReport health = evaluateModelHealth(model);
            modelInfo.put("status", health.status);
            modelInfo.put("accuracyDrop", health.accuracyDrop);
            modelInfo.put("recentPredictions", health.recentPredictionCount);
            
            // 计算运行天数
            if (model.getTrainedAt() != null) {
                long days = java.time.temporal.ChronoUnit.DAYS
                        .between(model.getTrainedAt(), LocalDateTime.now());
                modelInfo.put("runningDays", days);
            }
            
            dashboard.put("activeModel", modelInfo);

            // 漂移状态
            DriftReport drift = detectDrift(model);
            dashboard.put("driftStatus", Map.of(
                    "dataDrift", drift.dataDriftScore,
                    "conceptDrift", drift.conceptDriftScore,
                    "needsAction", drift.needsAction
            ));
        }

        // 训练数据统计
        Map<String, Object> dataStats = new LinkedHashMap<>();
        dataStats.put("totalSamples", trainingSampleRepository.countByWorkspaceId(workspaceId));
        dataStats.put("faultSamples", trainingSampleRepository.countFaultSamples(workspaceId));
        dataStats.put("normalSamples", trainingSampleRepository.countNormalSamples(workspaceId));
        dashboard.put("trainingData", dataStats);

        // 模型历史
        List<MLModel> allModels = mlModelRepository.findByWorkspaceId(workspaceId);
        List<Map<String, Object>> history = new ArrayList<>();
        for (MLModel m : allModels) {
            Map<String, Object> h = new LinkedHashMap<>();
            h.put("id", m.getId().toString());
            h.put("version", m.getVersion());
            h.put("trainedAt", m.getTrainedAt() != null ? m.getTrainedAt().toString() : null);
            h.put("accuracy", m.getValidationAccuracy());
            h.put("isActive", m.getIsActive());
            history.add(h);
        }
        dashboard.put("modelHistory", history);

        return dashboard;
    }

    // 内部类

    public static class ModelHealthReport {
        public UUID modelId;
        public double originalAccuracy;
        public double currentAccuracy;
        public double accuracyDrop;
        public String status; // HEALTHY, DEGRADED, POOR
        public String retrainReason;
        public int recentPredictionCount;

        public static ModelHealthReport retrainReason(String reason) {
            ModelHealthReport report = new ModelHealthReport();
            report.retrainReason = reason;
            return report;
        }
    }

    public static class DriftReport {
        public UUID modelId;
        public double dataDriftScore;    // 0-1, 数据漂移分数
        public double conceptDriftScore; // 0-1, 概念漂移分数
        public boolean needsAction;
    }
}
