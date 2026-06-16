package com.llmops.knowledge.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.knowledge.dto.PredictionResultDTO;
import com.llmops.knowledge.dto.SensorFeaturesDTO;
import com.llmops.knowledge.dto.SensorFeaturesDTO.*;
import com.llmops.knowledge.entity.Equipment;
import com.llmops.knowledge.entity.MLModel;
import com.llmops.knowledge.entity.PredictionResult;
import com.llmops.knowledge.repository.EquipmentRepository;
import com.llmops.knowledge.repository.MLModelRepository;
import com.llmops.knowledge.repository.PredictionResultRepository;
import com.llmops.knowledge.repository.SensorDataRepository;
import com.llmops.knowledge.repository.AlertRecordRepository;
import com.llmops.knowledge.repository.FaultCaseRepository;
import com.llmops.knowledge.entity.AlertRecord;
import com.llmops.knowledge.entity.FaultCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import weka.classifiers.trees.RandomForest;
import weka.core.Attribute;
import weka.core.DenseInstance;
import weka.core.Instance;
import weka.core.Instances;

import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 预测服务
 * 使用ML模型进行故障概率预测和异常检测
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PredictionService {

    private final FeatureEngineeringService featureEngineeringService;
    private final PredictionResultRepository predictionResultRepository;
    private final EquipmentRepository equipmentRepository;
    private final SensorDataRepository sensorDataRepository;
    private final ModelTrainingService modelTrainingService;
    private final MLModelRepository mlModelRepository;
    private final AlertRecordRepository alertRecordRepository;
    private final FaultCaseRepository faultCaseRepository;
    private final ObjectMapper objectMapper;
    private final PredictionThresholdService predictionThresholdService;
    
    // 默认工作空间ID
    private static final UUID DEFAULT_WORKSPACE_ID = UUID.fromString("4425f619-0708-4616-8a3a-5a60eaf708f3");

    // 预训练模型（实际项目中应从文件加载）
    private RandomForest faultPredictionModel;
    private boolean modelLoaded = false;

    /**
     * 执行设备故障预测
     */
    @Transactional
    public PredictionResultDTO predictFaultProbability(UUID equipmentId) {
        // 获取设备信息
        Equipment equipment = equipmentRepository.findById(equipmentId).orElse(null);
        String equipmentCode = equipment != null ? equipment.getEquipmentCode() : "";
        String equipmentName = equipment != null ? equipment.getName() : "";

        // 解析设备类型：优先使用设备台账中的 equipmentType，否则按名称关键词推断
        String equipmentType = resolveEquipmentType(equipment);

        // 加载可配置阈值（按设备类型匹配，回退到DEFAULT）
        PredictionThresholdService.ResolvedThresholds thresholds =
                predictionThresholdService.getResolvedThresholds(DEFAULT_WORKSPACE_ID, equipmentType);

        // 提取特征（传入特征工程阈值）
        SensorFeaturesDTO features = featureEngineeringService.extractFeatures(
                equipmentId, thresholds.toFeatureThresholds());
        if (features == null) {
            log.warn("无法提取设备特征: {}", equipmentId);
            return null;
        }

        // 执行预测
        PredictionResult predictionResult = doPrediction(equipmentId, features, thresholds);

        // 转换为DTO
        return PredictionResultDTO.builder()
                .id(predictionResult.getId().toString())
                .equipmentId(equipmentId.toString())
                .equipmentCode(equipmentCode)
                .equipmentName(equipmentName)
                .predictionType(predictionResult.getPredictionType())
                .faultProbability(predictionResult.getFaultProbability())
                .predictedFaultType(predictionResult.getPredictedFaultType())
                .remainingLifeHours(predictionResult.getRemainingLifeHours())
                .anomalyScore(predictionResult.getAnomalyScore())
                .confidence(predictionResult.getConfidence())
                .riskLevel(predictionResult.getRiskLevel())
                .factors(parseFactors(predictionResult.getFactors()))
                .recommendation(generateRecommendation(predictionResult))
                .createdAt(predictionResult.getCreatedAt().toString())
                .sensorFeatures(features)
                .build();
    }

    /**
     * 执行预测核心逻辑
     */
    private PredictionResult doPrediction(UUID equipmentId, SensorFeaturesDTO features,
                                           PredictionThresholdService.ResolvedThresholds thresholds) {
        // 尝试使用ML模型预测
        UUID workspaceId = UUID.fromString(features.getEquipmentFeatures() != null ? 
                "4425f619-0708-4616-8a3a-5a60eaf708f3" : UUID.randomUUID().toString());
        
        double faultProbability = 0.0;
        double confidence = 0.8;
        String faultType = "未知故障";
        List<String> factors = new ArrayList<>();
        boolean usedMLModel = false;
        
        // 冷启动检测：判断ML模型是否就绪
        boolean modelReady = modelTrainingService.isModelReady(workspaceId);
        
        // 尝试获取激活的ML模型
        RandomForest mlModel = null;
        if (modelReady) {
            mlModel = modelTrainingService.getActiveModel(workspaceId);
        }
        
        if (mlModel != null) {
            try {
                // 使用ML模型预测
                Map<String, Double> featureMap = extractFeatureMap(features);
                faultProbability = modelTrainingService.predict(
                        mlModelRepository.findActiveModel(workspaceId).map(MLModel::getId).orElse(null),
                        featureMap
                );
                confidence = 0.9; // ML模型置信度更高
                usedMLModel = true;
                factors.add("使用ML模型预测");
                log.info("使用ML模型预测: equipmentId={}, probability={}", equipmentId, faultProbability);
            } catch (Exception e) {
                log.warn("ML模型预测失败，回退到规则引擎: {}", e.getMessage());
            }
        } else {
            log.info("ML模型未就绪(workspaceId={}), 使用规则引擎预测: equipmentId={}", workspaceId, equipmentId);
        }
        
        // 如果ML模型不可用或预测失败，使用规则引擎
        if (!usedMLModel) {
            FaultPredictionResult faultResult = calculateFaultProbability(features, thresholds);
            faultProbability = faultResult.probability();
            faultType = faultResult.faultType();
            confidence = faultResult.confidence();
            factors = faultResult.factors();
        }

        // 计算剩余寿命
        Integer remainingLife = calculateRemainingLife(features, faultProbability, thresholds);

        // 检测异常
        AnomalyResult anomalyResult = detectAnomaly(features, thresholds);

        // 确定风险级别
        String riskLevel = determineRiskLevel(faultProbability, anomalyResult.score, thresholds);
        
        // 如果未使用ML模型，根据特征预测故障类型
        if (!usedMLModel) {
            faultType = predictFaultType(features, faultProbability, thresholds);
        } else {
            // ML模型预测后，根据概率和特征推断故障类型
            faultType = inferFaultTypeFromFeatures(features, faultProbability, thresholds);
        }

        // 构建结果实体
        PredictionResult result = PredictionResult.builder()
                .workspaceId(workspaceId)
                .equipmentId(equipmentId)
                .predictionType("FAULT_PROBABILITY")
                .faultProbability(BigDecimal.valueOf(faultProbability).setScale(2, RoundingMode.HALF_UP))
                .predictedFaultType(faultType)
                .remainingLifeHours(remainingLife)
                .anomalyScore(BigDecimal.valueOf(anomalyResult.score).setScale(2, RoundingMode.HALF_UP))
                .confidence(BigDecimal.valueOf(confidence).setScale(2, RoundingMode.HALF_UP))
                .riskLevel(riskLevel)
                .factors(toJson(factors))
                .sensorFeatures(toJson(features))
                .modelVersion(usedMLModel ? "ML-1.0" : (modelReady ? "RULE-1.0-ML-FALLBACK" : "RULE-1.0-COLD-START"))
                .build();

        return predictionResultRepository.save(result);
    }

    /**
     * 从SensorFeaturesDTO提取特征Map供ML模型使用
     */
    private Map<String, Double> extractFeatureMap(SensorFeaturesDTO features) {
        Map<String, Double> map = new HashMap<>();
        
        if (features.getSensorFeatures() != null) {
            // 振动特征
            SingleSensorFeatures vib = features.getSensorFeatures().get("VIBRATION");
            if (vib != null) {
                map.put("vibration_mean", vib.getMean1h() != null ? vib.getMean1h() : 0.0);
                map.put("vibration_std", vib.getStd1h() != null ? vib.getStd1h() : 0.0);
                map.put("vibration_max", vib.getMax1h() != null ? vib.getMax1h() : 0.0);
                map.put("vibration_trend", vib.getTrendSlope() != null ? vib.getTrendSlope() : 0.0);
            }
            
            // 温度特征
            SingleSensorFeatures temp = features.getSensorFeatures().get("TEMPERATURE");
            if (temp != null) {
                map.put("temperature_mean", temp.getMean1h() != null ? temp.getMean1h() : 0.0);
                map.put("temperature_std", temp.getStd1h() != null ? temp.getStd1h() : 0.0);
                map.put("temperature_max", temp.getMax1h() != null ? temp.getMax1h() : 0.0);
                map.put("temperature_trend", temp.getTrendSlope() != null ? temp.getTrendSlope() : 0.0);
            }
            
            // 电流特征
            SingleSensorFeatures current = features.getSensorFeatures().get("CURRENT");
            if (current != null) {
                map.put("current_mean", current.getMean1h() != null ? current.getMean1h() : 0.0);
                map.put("current_std", current.getStd1h() != null ? current.getStd1h() : 0.0);
                map.put("current_max", current.getMax1h() != null ? current.getMax1h() : 0.0);
                map.put("current_trend", current.getTrendSlope() != null ? current.getTrendSlope() : 0.0);
            }
            
            // 压力特征
            SingleSensorFeatures pressure = features.getSensorFeatures().get("PRESSURE");
            if (pressure != null) {
                map.put("pressure_mean", pressure.getMean1h() != null ? pressure.getMean1h() : 0.0);
                map.put("pressure_std", pressure.getStd1h() != null ? pressure.getStd1h() : 0.0);
            }
        }
        
        // 设备特征
        EquipmentFeatures equip = features.getEquipmentFeatures();
        if (equip != null) {
            map.put("running_hours", equip.getRunningDays() != null ? equip.getRunningDays() * 24.0 : 0.0);
            map.put("historical_faults", equip.getHistoricalFaults() != null ? equip.getHistoricalFaults().doubleValue() : 0.0);
            map.put("days_since_maintenance", equip.getDaysSinceLastMaintenance() != null ? equip.getDaysSinceLastMaintenance().doubleValue() : 0.0);
        }
        
        // 填充默认值
        String[] requiredFeatures = {"vibration_mean", "vibration_std", "vibration_max", "vibration_trend",
                "temperature_mean", "temperature_std", "temperature_max", "temperature_trend",
                "current_mean", "current_std", "current_max", "current_trend",
                "pressure_mean", "pressure_std", "running_hours", "historical_faults", "days_since_maintenance"};
        for (String feature : requiredFeatures) {
            map.putIfAbsent(feature, 0.0);
        }
        
        return map;
    }

    /**
     * 根据特征推断故障类型
     */
    private String inferFaultTypeFromFeatures(SensorFeaturesDTO features, double probability,
                                               PredictionThresholdService.ResolvedThresholds thresholds) {
        if (probability < thresholds.getFaultTypeProbThreshold()) return "无";
        
        if (features.getSensorFeatures() == null) return "未知故障";
        
        // 分析各传感器特征判断故障类型
        SingleSensorFeatures vib = features.getSensorFeatures().get("VIBRATION");
        SingleSensorFeatures temp = features.getSensorFeatures().get("TEMPERATURE");
        SingleSensorFeatures current = features.getSensorFeatures().get("CURRENT");
        
        if (vib != null && vib.getMean1h() != null && vib.getMean1h() > thresholds.getVibrationFaultThreshold()) {
            return "轴承磨损";
        }
        if (temp != null && temp.getMean1h() != null && temp.getMean1h() > thresholds.getTemperatureFaultThreshold()) {
            return "冷却系统异常";
        }
        if (current != null && current.getMean1h() != null && current.getMean1h() > thresholds.getCurrentFaultThreshold()) {
            return "电机过载";
        }
        
        return "设备异常";
    }

    /**
     * 计算故障概率
     * 使用多因素加权模型
     */
    private FaultPredictionResult calculateFaultProbability(SensorFeaturesDTO features,
                                                             PredictionThresholdService.ResolvedThresholds thresholds) {
        List<String> factors = new ArrayList<>();
        double probability = 0.0;
        double confidence = 0.8;

        if (features.getSensorFeatures() == null || features.getSensorFeatures().isEmpty()) {
            return new FaultPredictionResult(0.0, "无数据", 0.5, factors);
        }

        // 遍历各传感器特征
        for (Map.Entry<String, SingleSensorFeatures> entry : features.getSensorFeatures().entrySet()) {
            String sensorType = entry.getKey();
            SingleSensorFeatures sensor = entry.getValue();

            // 检查接近阈值
            if (Boolean.TRUE.equals(sensor.getNearThreshold())) {
                probability += thresholds.getNearThresholdScore();
                factors.add(sensorType + "接近阈值上限");
            }

            // 检查趋势上升
            if ("rising".equals(sensor.getTrendDirection())) {
                probability += thresholds.getRisingTrendScore();
                factors.add(sensorType + "呈上升趋势");
            }

            // 检查距离阈值比例
            if (sensor.getDistanceToMaxRatio() != null && sensor.getDistanceToMaxRatio() < thresholds.getDistanceRatioThreshold()) {
                probability += thresholds.getDistanceRatioScore();
                factors.add(sensorType + "距上限<" + Math.round(thresholds.getDistanceRatioThreshold() * 100) + "%");
            }

            // 检查当前值异常
            if (sensor.getCurrentValue() != null && sensor.getThresholdMax() != null) {
                if (sensor.getCurrentValue() > sensor.getThresholdMax()) {
                    probability += thresholds.getOverLimitScore();
                    factors.add(sensorType + "已超限");
                }
            }
        }

        // 设备级因素
        EquipmentFeatures equip = features.getEquipmentFeatures();
        if (equip != null) {
            // 历史故障影响
            if (equip.getHistoricalFaults() != null && equip.getHistoricalFaults() > thresholds.getHistFaultCountThreshold()) {
                probability += thresholds.getHistFaultScore();
                factors.add("历史故障次数较多");
            }

            // 最近故障
            if (equip.getRecentFaults30d() != null && equip.getRecentFaults30d() > 0) {
                probability += equip.getRecentFaults30d() * thresholds.getRecentFaultMultiplier();
                factors.add("近30天有" + equip.getRecentFaults30d() + "次故障");
            }

            // 健康评分影响
            if (equip.getHealthScore() != null && equip.getHealthScore() < thresholds.getHealthScoreThreshold()) {
                probability += (100 - equip.getHealthScore()) * thresholds.getHealthScorePenaltyMultiplier();
                factors.add("健康评分偏低");
            }
        }

        // 限制概率范围
        probability = Math.min(100, Math.max(0, probability));

        // 确定预测故障类型
        String faultType = predictFaultType(features, probability, thresholds);

        return new FaultPredictionResult(probability, faultType, confidence, factors);
    }

    /**
     * 预测故障类型
     */
    private String predictFaultType(SensorFeaturesDTO features, double probability,
                                     PredictionThresholdService.ResolvedThresholds thresholds) {
        if (probability < thresholds.getFaultTypeProbThreshold()) return "无";

        // 根据传感器特征判断故障类型
        Map<String, SingleSensorFeatures> sensors = features.getSensorFeatures();
        
        if (sensors.containsKey("VIBRATION")) {
            SingleSensorFeatures vib = sensors.get("VIBRATION");
            if (vib != null && "rising".equals(vib.getTrendDirection())) {
                return "轴承磨损";
            }
        }
        
        if (sensors.containsKey("TEMPERATURE")) {
            SingleSensorFeatures temp = sensors.get("TEMPERATURE");
            if (temp != null && "rising".equals(temp.getTrendDirection())) {
                return "冷却系统异常";
            }
        }
        
        if (sensors.containsKey("CURRENT")) {
            SingleSensorFeatures current = sensors.get("CURRENT");
            if (current != null && current.getCurrentValue() != null && 
                current.getThresholdMax() != null && 
                current.getCurrentValue() > current.getThresholdMax() * 0.9) {
                return "电机过载";
            }
        }

        return "未知故障";
    }

    /**
     * 计算剩余寿命
     */
    private Integer calculateRemainingLife(SensorFeaturesDTO features, double faultProbability,
                                            PredictionThresholdService.ResolvedThresholds thresholds) {
        int baseLife = thresholds.getBaseLifetimeHours();

        // 根据故障概率调整
        double reduction = faultProbability / 100.0;
        int remainingLife = (int) (baseLife * (1 - reduction));

        // 根据设备运行时间调整
        EquipmentFeatures equip = features.getEquipmentFeatures();
        if (equip != null && equip.getRunningDays() != null) {
            int runningHours = equip.getRunningDays() * 24;
            remainingLife = Math.max(0, remainingLife - runningHours);
        }

        return remainingLife;
    }

    /**
     * 异常检测
     */
    private AnomalyResult detectAnomaly(SensorFeaturesDTO features,
                                         PredictionThresholdService.ResolvedThresholds thresholds) {
        double anomalyScore = 0.0;
        
        if (features.getSensorFeatures() == null) {
            return new AnomalyResult(0.0);
        }

        // 计算综合异常分数
        for (SingleSensorFeatures sensor : features.getSensorFeatures().values()) {
            // 基于标准差的异常检测
            if (sensor.getStd1h() != null && sensor.getMean1h() != null && sensor.getCurrentValue() != null) {
                double zScore = Math.abs(sensor.getCurrentValue() - sensor.getMean1h()) / Math.max(sensor.getStd1h(), 0.01);
                if (zScore > thresholds.getZscoreHighThreshold()) {
                    anomalyScore += thresholds.getZscoreHighScore();
                } else if (zScore > thresholds.getZscoreMediumThreshold()) {
                    anomalyScore += thresholds.getZscoreMediumScore();
                }
            }

            // 基于阈值的异常检测
            if (Boolean.TRUE.equals(sensor.getNearThreshold())) {
                anomalyScore += thresholds.getNearThresholdAnomalyScore();
            }
        }

        // 归一化
        anomalyScore = Math.min(100, anomalyScore);

        return new AnomalyResult(anomalyScore);
    }

    /**
     * 确定风险级别
     */
    private String determineRiskLevel(double faultProbability, double anomalyScore,
                                       PredictionThresholdService.ResolvedThresholds thresholds) {
        double combinedScore = faultProbability * thresholds.getFaultWeight() + anomalyScore * thresholds.getAnomalyWeight();
        
        if (combinedScore >= thresholds.getRiskCriticalThreshold()) return "critical";
        if (combinedScore >= thresholds.getRiskHighThreshold()) return "high";
        if (combinedScore >= thresholds.getRiskMediumThreshold()) return "medium";
        return "low";
    }

    /**
     * 生成建议
     */
    private String generateRecommendation(PredictionResult result) {
        String riskLevel = result.getRiskLevel();
        String faultType = result.getPredictedFaultType();
        
        if ("critical".equals(riskLevel)) {
            return "建议立即停机检查，" + faultType + "风险极高";
        } else if ("high".equals(riskLevel)) {
            return "建议24小时内安排维护，重点关注" + faultType;
        } else if ("medium".equals(riskLevel)) {
            return "建议一周内安排预防性维护";
        } else {
            return "设备运行状态良好，继续常规监控";
        }
    }

    /**
     * 批量预测
     */
    @Transactional
    public List<PredictionResultDTO> predictBatch(List<UUID> equipmentIds) {
        List<PredictionResultDTO> results = new ArrayList<>();
        for (UUID equipmentId : equipmentIds) {
            try {
                PredictionResultDTO result = predictFaultProbability(equipmentId);
                if (result != null) {
                    results.add(result);
                }
            } catch (Exception e) {
                log.error("预测失败: {}", equipmentId, e);
            }
        }
        return results;
    }

    /**
     * 获取设备最新预测结果
     */
    public PredictionResultDTO getLatestPrediction(UUID equipmentId) {
        PredictionResult result = predictionResultRepository
                .findFirstByEquipmentIdAndPredictionTypeOrderByCreatedAtDesc(equipmentId, "FAULT_PROBABILITY")
                .orElse(null);
        
        if (result == null) return null;

        Equipment equipment = equipmentRepository.findById(equipmentId).orElse(null);

        return PredictionResultDTO.builder()
                .id(result.getId().toString())
                .equipmentId(equipmentId.toString())
                .equipmentCode(equipment != null ? equipment.getEquipmentCode() : "")
                .equipmentName(equipment != null ? equipment.getName() : "")
                .predictionType(result.getPredictionType())
                .faultProbability(result.getFaultProbability())
                .predictedFaultType(result.getPredictedFaultType())
                .remainingLifeHours(result.getRemainingLifeHours())
                .anomalyScore(result.getAnomalyScore())
                .confidence(result.getConfidence())
                .riskLevel(result.getRiskLevel())
                .factors(parseFactors(result.getFactors()))
                .createdAt(result.getCreatedAt().toString())
                .build();
    }

    // 辅助方法

    /**
     * 解析设备类型：优先使用设备台账中的 equipmentType，否则按名称关键词推断
     */
    private String resolveEquipmentType(Equipment equipment) {
        if (equipment == null) return "DEFAULT";
        // 优先使用台账中显式设置的设备类型
        if (equipment.getEquipmentType() != null && !equipment.getEquipmentType().isEmpty()) {
            return equipment.getEquipmentType();
        }
        // 回退：按名称关键词推断
        String name = equipment.getName();
        if (name == null) return "DEFAULT";
        String lower = name.toLowerCase();
        if (lower.contains("泵")) return "pump";
        if (lower.contains("压缩") || lower.contains("空压")) return "compressor";
        if (lower.contains("电机") || lower.contains("马达")) return "motor";
        if (lower.contains("减速")) return "gearbox";
        if (lower.contains("数控") || lower.contains("加工中心") || lower.contains("cnc")) return "cnc";
        if (lower.contains("输送")) return "conveyor";
        if (lower.contains("机器人") || lower.contains("机械臂")) return "robot";
        if (lower.contains("焊")) return "welder";
        return "DEFAULT";
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return null;
        }
    }

    private List<String> parseFactors(String json) {
        if (json == null || json.isEmpty()) return new ArrayList<>();
        try {
            return objectMapper.readValue(json, 
                    objectMapper.getTypeFactory().constructCollectionType(List.class, String.class));
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }
    
    // ==================== 定时任务 ====================
    
    /**
     * 定时预测任务 - 每5分钟执行一次
     * 对所有设备执行故障预测
     */
    @Scheduled(fixedRate = 300000, initialDelay = 60000)
    public void scheduledPrediction() {
        log.info("[Scheduled] 开始定时预测任务");
        
        try {
            // 获取所有设备
            List<Equipment> equipments = equipmentRepository.findByWorkspaceId(DEFAULT_WORKSPACE_ID);
            
            if (equipments.isEmpty()) {
                log.warn("[Scheduled] 没有找到设备，跳过预测");
                return;
            }
            
            int successCount = 0;
            int alertCount = 0;
            int caseCount = 0;
            
            for (Equipment equipment : equipments) {
                try {
                    // 执行预测
                    PredictionResultDTO result = predictFaultProbability(equipment.getId());
                    
                    if (result != null) {
                        successCount++;
                        
                        // 高风险设备生成预警并自动创建故障案例
                        if ("high".equals(result.getRiskLevel()) || "critical".equals(result.getRiskLevel())) {
                            createAlert(equipment, result);
                            alertCount++;
                            
                            // 自动创建故障案例
                            if (createFaultCase(equipment, result)) {
                                caseCount++;
                            }
                        }
                    }
                } catch (Exception e) {
                    log.error("[Scheduled] 预测失败: equipmentId={}, error={}", equipment.getId(), e.getMessage());
                }
            }
            
            log.info("[Scheduled] 定时预测完成: 成功={}, 生成预警={}, 创建案例={}", successCount, alertCount, caseCount);
            
        } catch (Exception e) {
            log.error("[Scheduled] 定时预测任务失败", e);
        }
    }
    
    /**
     * 创建预警记录
     */
    private void createAlert(Equipment equipment, PredictionResultDTO prediction) {
        try {
            AlertRecord alert = new AlertRecord();
            alert.setWorkspaceId(DEFAULT_WORKSPACE_ID);
            alert.setEquipmentId(equipment.getId());
            alert.setAlertLevel("critical".equals(prediction.getRiskLevel()) ? "critical" : "high");
            alert.setAlertType("PREDICTION");
            alert.setTitle("【" + ("critical".equals(prediction.getRiskLevel()) ? "严重" : "警告") + "】设备故障预警");
            alert.setMessage(String.format(
                    "%s - 故障概率: %.1f%%, 风险级别: %s, 预计故障类型: %s",
                    equipment.getName(),
                    prediction.getFaultProbability().doubleValue(),
                    prediction.getRiskLevel(),
                    prediction.getPredictedFaultType()
            ));
            alert.setNotificationStatus("pending");
            alert.setAcknowledged(false);
            
            alertRecordRepository.save(alert);
            
            log.info("[Scheduled] 生成预警: equipment={}, riskLevel={}", equipment.getName(), prediction.getRiskLevel());
            
        } catch (Exception e) {
            log.error("[Scheduled] 创建预警失败: equipmentId={}", equipment.getId(), e);
        }
    }
    
    /**
     * 自动创建故障案例（预测预警触发）
     */
    private boolean createFaultCase(Equipment equipment, PredictionResultDTO prediction) {
        try {
            // 检查是否已存在待处理的故障案例
            List<FaultCase> existingCases = faultCaseRepository.findByEquipmentIdAndStatusIn(
                    equipment.getId(),
                    Arrays.asList("PENDING_DIAGNOSIS", "DIAGNOSING", "PENDING_ACTION")
            );
            
            if (!existingCases.isEmpty()) {
                log.info("[Scheduled] 设备已有待处理案例，跳过创建: equipmentId={}", equipment.getId());
                return false;
            }
            
            // 创建新的故障案例
            FaultCase faultCase = new FaultCase();
            faultCase.setWorkspaceId(DEFAULT_WORKSPACE_ID);
            faultCase.setEquipmentId(equipment.getId());
            faultCase.setTitle(equipment.getName() + " - 预测故障预警");
            faultCase.setDescription(String.format(
                    "预测性维护系统预警：故障概率 %.1f%%，风险级别 %s，预计故障类型：%s",
                    prediction.getFaultProbability().doubleValue(),
                    prediction.getRiskLevel(),
                    prediction.getPredictedFaultType() != null ? prediction.getPredictedFaultType() : "未知"
            ));
            faultCase.setStatus("PENDING_DIAGNOSIS");
            faultCase.setRiskLevel(prediction.getRiskLevel());
            faultCase.setSopProgress(0);
            
            // 保存故障案例
            faultCaseRepository.save(faultCase);
            
            log.info("[Scheduled] 自动创建故障案例: equipmentId={}, caseId={}, riskLevel={}", 
                    equipment.getId(), faultCase.getId(), prediction.getRiskLevel());
            
            return true;
            
        } catch (Exception e) {
            log.error("[Scheduled] 创建故障案例失败: equipmentId={}", equipment.getId(), e);
            return false;
        }
    }

    // 内部结果类
    private record FaultPredictionResult(double probability, String faultType, double confidence, List<String> factors) {}
    private record AnomalyResult(double score) {}
}
