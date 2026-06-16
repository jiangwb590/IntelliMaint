package com.llmops.knowledge.service;

import com.llmops.knowledge.dto.PredictionThresholdConfigDTO;
import com.llmops.knowledge.entity.PredictionThresholdConfig;
import com.llmops.knowledge.repository.PredictionThresholdConfigRepository;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 预测性维护阈值配置服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PredictionThresholdService {

    private static final String DEFAULT_EQUIPMENT_TYPE = "DEFAULT";

    private final PredictionThresholdConfigRepository repository;

    /**
     * 获取已解析的阈值（DB值覆盖硬编码默认值，保证所有字段非null）
     */
    public ResolvedThresholds getResolvedThresholds(UUID workspaceId) {
        return getResolvedThresholds(workspaceId, DEFAULT_EQUIPMENT_TYPE);
    }

    public ResolvedThresholds getResolvedThresholds(UUID workspaceId, String equipmentType) {
        PredictionThresholdConfig config = repository
                .findByWorkspaceIdAndEquipmentType(workspaceId, equipmentType)
                .or(() -> repository.findByWorkspaceIdAndEquipmentType(workspaceId, DEFAULT_EQUIPMENT_TYPE))
                .orElse(null);
        return ResolvedThresholds.from(config);
    }

    /**
     * 获取工作空间所有阈值配置
     */
    public List<PredictionThresholdConfigDTO> getConfigs(UUID workspaceId) {
        return repository.findByWorkspaceId(workspaceId)
                .stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    /**
     * 获取指定设备类型阈值配置
     */
    public PredictionThresholdConfigDTO getConfig(UUID workspaceId, String equipmentType) {
        return repository.findByWorkspaceIdAndEquipmentType(workspaceId, equipmentType)
                .or(() -> repository.findByWorkspaceIdAndEquipmentType(workspaceId, DEFAULT_EQUIPMENT_TYPE))
                .map(this::toDTO)
                .orElse(null);
    }

    /**
     * 创建新的预测阈值配置（设备类型不能重复）
     */
    @Transactional
    public PredictionThresholdConfigDTO createConfig(UUID workspaceId, String equipmentType, UpdatePredictionThresholdRequest req) {
        if (repository.findByWorkspaceIdAndEquipmentType(workspaceId, equipmentType).isPresent()) {
            throw new IllegalArgumentException("设备类型 " + equipmentType + " 的阈值配置已存在");
        }
        PredictionThresholdConfig config = new PredictionThresholdConfig();
        config.setWorkspaceId(workspaceId);
        config.setEquipmentType(equipmentType);

        // 风险等级边界
        if (req.getRiskCriticalThreshold() != null) config.setRiskCriticalThreshold(req.getRiskCriticalThreshold());
        if (req.getRiskHighThreshold() != null) config.setRiskHighThreshold(req.getRiskHighThreshold());
        if (req.getRiskMediumThreshold() != null) config.setRiskMediumThreshold(req.getRiskMediumThreshold());
        if (req.getFaultWeight() != null) config.setFaultWeight(req.getFaultWeight());
        if (req.getAnomalyWeight() != null) config.setAnomalyWeight(req.getAnomalyWeight());

        // 规则引擎评分
        if (req.getNearThresholdScore() != null) config.setNearThresholdScore(req.getNearThresholdScore());
        if (req.getRisingTrendScore() != null) config.setRisingTrendScore(req.getRisingTrendScore());
        if (req.getDistanceRatioThreshold() != null) config.setDistanceRatioThreshold(req.getDistanceRatioThreshold());
        if (req.getDistanceRatioScore() != null) config.setDistanceRatioScore(req.getDistanceRatioScore());
        if (req.getOverLimitScore() != null) config.setOverLimitScore(req.getOverLimitScore());

        // 历史与健康因素
        if (req.getHistFaultCountThreshold() != null) config.setHistFaultCountThreshold(req.getHistFaultCountThreshold());
        if (req.getHistFaultScore() != null) config.setHistFaultScore(req.getHistFaultScore());
        if (req.getRecentFaultMultiplier() != null) config.setRecentFaultMultiplier(req.getRecentFaultMultiplier());
        if (req.getHealthScoreThreshold() != null) config.setHealthScoreThreshold(req.getHealthScoreThreshold());
        if (req.getHealthScorePenaltyMultiplier() != null) config.setHealthScorePenaltyMultiplier(req.getHealthScorePenaltyMultiplier());

        // 故障类型推断 & 剩余寿命
        if (req.getVibrationFaultThreshold() != null) config.setVibrationFaultThreshold(req.getVibrationFaultThreshold());
        if (req.getTemperatureFaultThreshold() != null) config.setTemperatureFaultThreshold(req.getTemperatureFaultThreshold());
        if (req.getCurrentFaultThreshold() != null) config.setCurrentFaultThreshold(req.getCurrentFaultThreshold());
        if (req.getFaultTypeProbThreshold() != null) config.setFaultTypeProbThreshold(req.getFaultTypeProbThreshold());
        if (req.getBaseLifetimeHours() != null) config.setBaseLifetimeHours(req.getBaseLifetimeHours());

        // 异常检测
        if (req.getZscoreHighThreshold() != null) config.setZscoreHighThreshold(req.getZscoreHighThreshold());
        if (req.getZscoreHighScore() != null) config.setZscoreHighScore(req.getZscoreHighScore());
        if (req.getZscoreMediumThreshold() != null) config.setZscoreMediumThreshold(req.getZscoreMediumThreshold());
        if (req.getZscoreMediumScore() != null) config.setZscoreMediumScore(req.getZscoreMediumScore());
        if (req.getNearThresholdAnomalyScore() != null) config.setNearThresholdAnomalyScore(req.getNearThresholdAnomalyScore());

        // 特征工程
        if (req.getNearThresholdRatio() != null) config.setNearThresholdRatio(req.getNearThresholdRatio());
        if (req.getTrendRisingThreshold() != null) config.setTrendRisingThreshold(req.getTrendRisingThreshold());
        if (req.getTrendFallingThreshold() != null) config.setTrendFallingThreshold(req.getTrendFallingThreshold());
        if (req.getFeatureLookbackHours() != null) config.setFeatureLookbackHours(req.getFeatureLookbackHours());

        if (req.getDescription() != null) config.setDescription(req.getDescription());

        config.setUpdatedAt(LocalDateTime.now());
        repository.save(config);

        log.info("预测阈值配置已创建: workspaceId={}, equipmentType={}", workspaceId, equipmentType);
        return toDTO(config);
    }

    /**
     * 删除预测阈值配置（不允许删除DEFAULT）
     */
    @Transactional
    public void deleteConfig(UUID workspaceId, String equipmentType) {
        if (DEFAULT_EQUIPMENT_TYPE.equals(equipmentType)) {
            throw new IllegalArgumentException("不允许删除默认(DEFAULT)阈值配置");
        }
        PredictionThresholdConfig config = repository
                .findByWorkspaceIdAndEquipmentType(workspaceId, equipmentType)
                .orElseThrow(() -> new IllegalArgumentException("设备类型 " + equipmentType + " 的阈值配置不存在"));
        repository.delete(config);
        log.info("预测阈值配置已删除: workspaceId={}, equipmentType={}", workspaceId, equipmentType);
    }

    /**
     * 更新阈值配置（仅更新非null字段，支持部分更新）
     */
    @Transactional
    public void updateConfig(UUID workspaceId, String equipmentType, UpdatePredictionThresholdRequest req) {
        PredictionThresholdConfig config = repository
                .findByWorkspaceIdAndEquipmentType(workspaceId, equipmentType)
                .orElseGet(() -> {
                    PredictionThresholdConfig newConfig = new PredictionThresholdConfig();
                    newConfig.setWorkspaceId(workspaceId);
                    newConfig.setEquipmentType(equipmentType);
                    return newConfig;
                });

        // 风险等级边界
        if (req.getRiskCriticalThreshold() != null) config.setRiskCriticalThreshold(req.getRiskCriticalThreshold());
        if (req.getRiskHighThreshold() != null) config.setRiskHighThreshold(req.getRiskHighThreshold());
        if (req.getRiskMediumThreshold() != null) config.setRiskMediumThreshold(req.getRiskMediumThreshold());
        if (req.getFaultWeight() != null) config.setFaultWeight(req.getFaultWeight());
        if (req.getAnomalyWeight() != null) config.setAnomalyWeight(req.getAnomalyWeight());

        // 规则引擎评分
        if (req.getNearThresholdScore() != null) config.setNearThresholdScore(req.getNearThresholdScore());
        if (req.getRisingTrendScore() != null) config.setRisingTrendScore(req.getRisingTrendScore());
        if (req.getDistanceRatioThreshold() != null) config.setDistanceRatioThreshold(req.getDistanceRatioThreshold());
        if (req.getDistanceRatioScore() != null) config.setDistanceRatioScore(req.getDistanceRatioScore());
        if (req.getOverLimitScore() != null) config.setOverLimitScore(req.getOverLimitScore());

        // 历史与健康因素
        if (req.getHistFaultCountThreshold() != null) config.setHistFaultCountThreshold(req.getHistFaultCountThreshold());
        if (req.getHistFaultScore() != null) config.setHistFaultScore(req.getHistFaultScore());
        if (req.getRecentFaultMultiplier() != null) config.setRecentFaultMultiplier(req.getRecentFaultMultiplier());
        if (req.getHealthScoreThreshold() != null) config.setHealthScoreThreshold(req.getHealthScoreThreshold());
        if (req.getHealthScorePenaltyMultiplier() != null) config.setHealthScorePenaltyMultiplier(req.getHealthScorePenaltyMultiplier());

        // 故障类型推断 & 剩余寿命
        if (req.getVibrationFaultThreshold() != null) config.setVibrationFaultThreshold(req.getVibrationFaultThreshold());
        if (req.getTemperatureFaultThreshold() != null) config.setTemperatureFaultThreshold(req.getTemperatureFaultThreshold());
        if (req.getCurrentFaultThreshold() != null) config.setCurrentFaultThreshold(req.getCurrentFaultThreshold());
        if (req.getFaultTypeProbThreshold() != null) config.setFaultTypeProbThreshold(req.getFaultTypeProbThreshold());
        if (req.getBaseLifetimeHours() != null) config.setBaseLifetimeHours(req.getBaseLifetimeHours());

        // 异常检测
        if (req.getZscoreHighThreshold() != null) config.setZscoreHighThreshold(req.getZscoreHighThreshold());
        if (req.getZscoreHighScore() != null) config.setZscoreHighScore(req.getZscoreHighScore());
        if (req.getZscoreMediumThreshold() != null) config.setZscoreMediumThreshold(req.getZscoreMediumThreshold());
        if (req.getZscoreMediumScore() != null) config.setZscoreMediumScore(req.getZscoreMediumScore());
        if (req.getNearThresholdAnomalyScore() != null) config.setNearThresholdAnomalyScore(req.getNearThresholdAnomalyScore());

        // 特征工程
        if (req.getNearThresholdRatio() != null) config.setNearThresholdRatio(req.getNearThresholdRatio());
        if (req.getTrendRisingThreshold() != null) config.setTrendRisingThreshold(req.getTrendRisingThreshold());
        if (req.getTrendFallingThreshold() != null) config.setTrendFallingThreshold(req.getTrendFallingThreshold());
        if (req.getFeatureLookbackHours() != null) config.setFeatureLookbackHours(req.getFeatureLookbackHours());

        if (req.getDescription() != null) config.setDescription(req.getDescription());

        config.setUpdatedAt(LocalDateTime.now());
        repository.save(config);

        log.info("预测阈值配置已更新: workspaceId={}, equipmentType={}", workspaceId, equipmentType);
    }

    private PredictionThresholdConfigDTO toDTO(PredictionThresholdConfig config) {
        PredictionThresholdConfigDTO dto = new PredictionThresholdConfigDTO();
        dto.setId(config.getId());
        dto.setWorkspaceId(config.getWorkspaceId());
        dto.setEquipmentType(config.getEquipmentType());

        dto.setRiskCriticalThreshold(config.getRiskCriticalThreshold());
        dto.setRiskHighThreshold(config.getRiskHighThreshold());
        dto.setRiskMediumThreshold(config.getRiskMediumThreshold());
        dto.setFaultWeight(config.getFaultWeight());
        dto.setAnomalyWeight(config.getAnomalyWeight());

        dto.setNearThresholdScore(config.getNearThresholdScore());
        dto.setRisingTrendScore(config.getRisingTrendScore());
        dto.setDistanceRatioThreshold(config.getDistanceRatioThreshold());
        dto.setDistanceRatioScore(config.getDistanceRatioScore());
        dto.setOverLimitScore(config.getOverLimitScore());

        dto.setHistFaultCountThreshold(config.getHistFaultCountThreshold());
        dto.setHistFaultScore(config.getHistFaultScore());
        dto.setRecentFaultMultiplier(config.getRecentFaultMultiplier());
        dto.setHealthScoreThreshold(config.getHealthScoreThreshold());
        dto.setHealthScorePenaltyMultiplier(config.getHealthScorePenaltyMultiplier());

        dto.setVibrationFaultThreshold(config.getVibrationFaultThreshold());
        dto.setTemperatureFaultThreshold(config.getTemperatureFaultThreshold());
        dto.setCurrentFaultThreshold(config.getCurrentFaultThreshold());
        dto.setFaultTypeProbThreshold(config.getFaultTypeProbThreshold());
        dto.setBaseLifetimeHours(config.getBaseLifetimeHours());

        dto.setZscoreHighThreshold(config.getZscoreHighThreshold());
        dto.setZscoreHighScore(config.getZscoreHighScore());
        dto.setZscoreMediumThreshold(config.getZscoreMediumThreshold());
        dto.setZscoreMediumScore(config.getZscoreMediumScore());
        dto.setNearThresholdAnomalyScore(config.getNearThresholdAnomalyScore());

        dto.setNearThresholdRatio(config.getNearThresholdRatio());
        dto.setTrendRisingThreshold(config.getTrendRisingThreshold());
        dto.setTrendFallingThreshold(config.getTrendFallingThreshold());
        dto.setFeatureLookbackHours(config.getFeatureLookbackHours());

        dto.setDescription(config.getDescription());
        dto.setUpdatedAt(config.getUpdatedAt());
        return dto;
    }

    /**
     * 创建请求体（equipmentType必填，其余字段可选）
     */
    @Data
    public static class CreatePredictionThresholdRequest extends UpdatePredictionThresholdRequest {
        private String equipmentType;
    }

    /**
     * 更新请求体（所有字段可选，仅非null字段会被更新）
     */
    @Data
    public static class UpdatePredictionThresholdRequest {
        // 风险等级边界
        private BigDecimal riskCriticalThreshold;
        private BigDecimal riskHighThreshold;
        private BigDecimal riskMediumThreshold;
        private BigDecimal faultWeight;
        private BigDecimal anomalyWeight;

        // 规则引擎评分
        private BigDecimal nearThresholdScore;
        private BigDecimal risingTrendScore;
        private BigDecimal distanceRatioThreshold;
        private BigDecimal distanceRatioScore;
        private BigDecimal overLimitScore;

        // 历史与健康因素
        private Integer histFaultCountThreshold;
        private BigDecimal histFaultScore;
        private BigDecimal recentFaultMultiplier;
        private BigDecimal healthScoreThreshold;
        private BigDecimal healthScorePenaltyMultiplier;

        // 故障类型推断 & 剩余寿命
        private BigDecimal vibrationFaultThreshold;
        private BigDecimal temperatureFaultThreshold;
        private BigDecimal currentFaultThreshold;
        private BigDecimal faultTypeProbThreshold;
        private Integer baseLifetimeHours;

        // 异常检测
        private BigDecimal zscoreHighThreshold;
        private BigDecimal zscoreHighScore;
        private BigDecimal zscoreMediumThreshold;
        private BigDecimal zscoreMediumScore;
        private BigDecimal nearThresholdAnomalyScore;

        // 特征工程
        private BigDecimal nearThresholdRatio;
        private BigDecimal trendRisingThreshold;
        private BigDecimal trendFallingThreshold;
        private Integer featureLookbackHours;

        private String description;
    }

    /**
     * 已解析阈值值对象 — 所有字段均有硬编码默认值，保证非null
     * DB中null值的字段使用默认值
     */
    @Data
    public static class ResolvedThresholds {
        // 风险等级边界
        private double riskCriticalThreshold = 70;
        private double riskHighThreshold = 50;
        private double riskMediumThreshold = 30;
        private double faultWeight = 0.7;
        private double anomalyWeight = 0.3;

        // 规则引擎评分
        private double nearThresholdScore = 15;
        private double risingTrendScore = 10;
        private double distanceRatioThreshold = 0.2;
        private double distanceRatioScore = 10;
        private double overLimitScore = 25;

        // 历史与健康因素
        private int histFaultCountThreshold = 3;
        private double histFaultScore = 10;
        private double recentFaultMultiplier = 5;
        private double healthScoreThreshold = 70;
        private double healthScorePenaltyMultiplier = 0.3;

        // 故障类型推断 & 剩余寿命
        private double vibrationFaultThreshold = 5.0;
        private double temperatureFaultThreshold = 70;
        private double currentFaultThreshold = 15;
        private double faultTypeProbThreshold = 30;
        private int baseLifetimeHours = 10000;

        // 异常检测
        private double zscoreHighThreshold = 3;
        private double zscoreHighScore = 30;
        private double zscoreMediumThreshold = 2;
        private double zscoreMediumScore = 15;
        private double nearThresholdAnomalyScore = 10;

        // 特征工程
        private double nearThresholdRatio = 0.1;
        private double trendRisingThreshold = 0.01;
        private double trendFallingThreshold = -0.01;
        private int featureLookbackHours = 24;

        /**
         * 从DB实体解析，null字段保留默认值
         */
        public static ResolvedThresholds from(PredictionThresholdConfig config) {
            ResolvedThresholds t = new ResolvedThresholds();
            if (config == null) return t;

            // 风险等级边界
            if (config.getRiskCriticalThreshold() != null)
                t.riskCriticalThreshold = config.getRiskCriticalThreshold().doubleValue();
            if (config.getRiskHighThreshold() != null)
                t.riskHighThreshold = config.getRiskHighThreshold().doubleValue();
            if (config.getRiskMediumThreshold() != null)
                t.riskMediumThreshold = config.getRiskMediumThreshold().doubleValue();
            if (config.getFaultWeight() != null)
                t.faultWeight = config.getFaultWeight().doubleValue();
            if (config.getAnomalyWeight() != null)
                t.anomalyWeight = config.getAnomalyWeight().doubleValue();

            // 规则引擎评分
            if (config.getNearThresholdScore() != null)
                t.nearThresholdScore = config.getNearThresholdScore().doubleValue();
            if (config.getRisingTrendScore() != null)
                t.risingTrendScore = config.getRisingTrendScore().doubleValue();
            if (config.getDistanceRatioThreshold() != null)
                t.distanceRatioThreshold = config.getDistanceRatioThreshold().doubleValue();
            if (config.getDistanceRatioScore() != null)
                t.distanceRatioScore = config.getDistanceRatioScore().doubleValue();
            if (config.getOverLimitScore() != null)
                t.overLimitScore = config.getOverLimitScore().doubleValue();

            // 历史与健康因素
            if (config.getHistFaultCountThreshold() != null)
                t.histFaultCountThreshold = config.getHistFaultCountThreshold();
            if (config.getHistFaultScore() != null)
                t.histFaultScore = config.getHistFaultScore().doubleValue();
            if (config.getRecentFaultMultiplier() != null)
                t.recentFaultMultiplier = config.getRecentFaultMultiplier().doubleValue();
            if (config.getHealthScoreThreshold() != null)
                t.healthScoreThreshold = config.getHealthScoreThreshold().doubleValue();
            if (config.getHealthScorePenaltyMultiplier() != null)
                t.healthScorePenaltyMultiplier = config.getHealthScorePenaltyMultiplier().doubleValue();

            // 故障类型推断 & 剩余寿命
            if (config.getVibrationFaultThreshold() != null)
                t.vibrationFaultThreshold = config.getVibrationFaultThreshold().doubleValue();
            if (config.getTemperatureFaultThreshold() != null)
                t.temperatureFaultThreshold = config.getTemperatureFaultThreshold().doubleValue();
            if (config.getCurrentFaultThreshold() != null)
                t.currentFaultThreshold = config.getCurrentFaultThreshold().doubleValue();
            if (config.getFaultTypeProbThreshold() != null)
                t.faultTypeProbThreshold = config.getFaultTypeProbThreshold().doubleValue();
            if (config.getBaseLifetimeHours() != null)
                t.baseLifetimeHours = config.getBaseLifetimeHours();

            // 异常检测
            if (config.getZscoreHighThreshold() != null)
                t.zscoreHighThreshold = config.getZscoreHighThreshold().doubleValue();
            if (config.getZscoreHighScore() != null)
                t.zscoreHighScore = config.getZscoreHighScore().doubleValue();
            if (config.getZscoreMediumThreshold() != null)
                t.zscoreMediumThreshold = config.getZscoreMediumThreshold().doubleValue();
            if (config.getZscoreMediumScore() != null)
                t.zscoreMediumScore = config.getZscoreMediumScore().doubleValue();
            if (config.getNearThresholdAnomalyScore() != null)
                t.nearThresholdAnomalyScore = config.getNearThresholdAnomalyScore().doubleValue();

            // 特征工程
            if (config.getNearThresholdRatio() != null)
                t.nearThresholdRatio = config.getNearThresholdRatio().doubleValue();
            if (config.getTrendRisingThreshold() != null)
                t.trendRisingThreshold = config.getTrendRisingThreshold().doubleValue();
            if (config.getTrendFallingThreshold() != null)
                t.trendFallingThreshold = config.getTrendFallingThreshold().doubleValue();
            if (config.getFeatureLookbackHours() != null)
                t.featureLookbackHours = config.getFeatureLookbackHours();

            return t;
        }

        /**
         * 提取特征工程阈值子集
         */
        public FeatureEngineeringService.FeatureThresholds toFeatureThresholds() {
            FeatureEngineeringService.FeatureThresholds ft = new FeatureEngineeringService.FeatureThresholds();
            ft.setNearThresholdRatio(nearThresholdRatio);
            ft.setTrendRisingThreshold(trendRisingThreshold);
            ft.setTrendFallingThreshold(trendFallingThreshold);
            ft.setFeatureLookbackHours(featureLookbackHours);
            return ft;
        }
    }
}
