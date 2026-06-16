package com.llmops.knowledge.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.knowledge.dto.SensorFeaturesDTO;
import com.llmops.knowledge.dto.SensorFeaturesDTO.*;
import com.llmops.knowledge.entity.Equipment;
import com.llmops.knowledge.entity.SensorData;
import com.llmops.knowledge.repository.EquipmentRepository;
import com.llmops.knowledge.repository.SensorDataRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * 特征工程服务
 * 从传感器数据提取ML模型所需的特征
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FeatureEngineeringService {

    private final SensorDataRepository sensorDataRepository;
    private final EquipmentRepository equipmentRepository;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    /**
     * 特征工程可配置阈值（从PredictionThresholdConfig传入）
     */
    @lombok.Data
    public static class FeatureThresholds {
        private double nearThresholdRatio = 0.1;
        private double trendRisingThreshold = 0.01;
        private double trendFallingThreshold = -0.01;
        private int featureLookbackHours = 24;
    }

    /**
     * 为设备提取预测特征（使用硬编码默认阈值，向后兼容）
     */
    public SensorFeaturesDTO extractFeatures(UUID equipmentId) {
        return extractFeatures(equipmentId, new FeatureThresholds());
    }

    /**
     * 为设备提取预测特征（使用可配置阈值）
     */
    public SensorFeaturesDTO extractFeatures(UUID equipmentId, FeatureThresholds thresholds) {
        // 获取设备信息
        Equipment equipment = equipmentRepository.findById(equipmentId).orElse(null);
        if (equipment == null) {
            log.warn("设备不存在: {}", equipmentId);
            return null;
        }

        // 获取传感器数据（过去N小时，可配置）
        LocalDateTime endTime = LocalDateTime.now();
        LocalDateTime startTime = endTime.minusHours(thresholds.getFeatureLookbackHours());
        List<SensorData> sensorDataList = sensorDataRepository
                .findByEquipmentIdAndTimestampBetweenOrderByTimestampDesc(equipmentId, startTime, endTime);

        if (sensorDataList.isEmpty()) {
            log.warn("设备无传感器数据: {}", equipmentId);
            return null;
        }

        // 按传感器类型分组
        Map<String, List<SensorData>> groupedData = new LinkedHashMap<>();
        for (SensorData data : sensorDataList) {
            groupedData.computeIfAbsent(data.getSensorType(), k -> new ArrayList<>()).add(data);
        }

        // 提取各传感器特征
        Map<String, SingleSensorFeatures> sensorFeatures = new LinkedHashMap<>();
        for (Map.Entry<String, List<SensorData>> entry : groupedData.entrySet()) {
            SingleSensorFeatures features = extractSingleSensorFeatures(entry.getValue(), thresholds);
            sensorFeatures.put(entry.getKey(), features);
        }

        // 提取设备级特征
        EquipmentFeatures equipmentFeatures = extractEquipmentFeatures(equipment, sensorDataList);

        return SensorFeaturesDTO.builder()
                .equipmentId(equipmentId.toString())
                .equipmentCode(equipment.getEquipmentCode())
                .sensorFeatures(sensorFeatures)
                .equipmentFeatures(equipmentFeatures)
                .build();
    }

    /**
     * 提取单个传感器的特征
     */
    private SingleSensorFeatures extractSingleSensorFeatures(List<SensorData> dataList, FeatureThresholds thresholds) {
        if (dataList == null || dataList.isEmpty()) {
            return SingleSensorFeatures.builder().build();
        }

        // 按时间排序
        dataList.sort((a, b) -> a.getTimestamp().compareTo(b.getTimestamp()));

        // 当前值（最新）
        SensorData latest = dataList.get(dataList.size() - 1);
        Double currentValue = latest.getValue();

        // 过去1小时数据
        LocalDateTime oneHourAgo = LocalDateTime.now().minusHours(1);
        List<SensorData> last1h = new ArrayList<>();
        for (SensorData data : dataList) {
            if (data.getTimestamp().isAfter(oneHourAgo)) {
                last1h.add(data);
            }
        }

        // 计算统计特征
        Double mean1h = null, std1h = null, max1h = null, min1h = null;
        if (!last1h.isEmpty()) {
            double[] values = last1h.stream().mapToDouble(SensorData::getValue).toArray();
            mean1h = calculateMean(values);
            std1h = calculateStd(values, mean1h);
            max1h = Arrays.stream(values).max().orElse(currentValue);
            min1h = Arrays.stream(values).min().orElse(currentValue);
        }

        // 计算趋势
        Double trendSlope = calculateTrendSlope(dataList);
        String trendDirection = determineTrendDirection(trendSlope, thresholds);

        // 计算与阈值的距离比例
        Double thresholdMin = latest.getThresholdMin();
        Double thresholdMax = latest.getThresholdMax();
        Double distanceToMinRatio = null;
        Double distanceToMaxRatio = null;
        Boolean nearThreshold = false;

        if (thresholdMin != null && thresholdMax != null) {
            double range = thresholdMax - thresholdMin;
            distanceToMinRatio = (currentValue - thresholdMin) / range;
            distanceToMaxRatio = (thresholdMax - currentValue) / range;
            nearThreshold = distanceToMinRatio < thresholds.getNearThresholdRatio() || distanceToMaxRatio < thresholds.getNearThresholdRatio();
        }

        // 24小时统计
        double[] allValues = dataList.stream().mapToDouble(SensorData::getValue).toArray();
        Double mean24h = calculateMean(allValues);
        Double std24h = calculateStd(allValues, mean24h);

        return SingleSensorFeatures.builder()
                .currentValue(currentValue)
                .mean1h(mean1h)
                .std1h(std1h)
                .max1h(max1h)
                .min1h(min1h)
                .range1h(max1h != null && min1h != null ? max1h - min1h : null)
                .trendSlope(trendSlope)
                .trendDirection(trendDirection)
                .distanceToMinRatio(distanceToMinRatio)
                .distanceToMaxRatio(distanceToMaxRatio)
                .nearThreshold(nearThreshold)
                .mean24h(mean24h)
                .std24h(std24h)
                .unit(latest.getUnit())
                .thresholdMin(thresholdMin)
                .thresholdMax(thresholdMax)
                .build();
    }

    /**
     * 提取设备级特征
     */
    private EquipmentFeatures extractEquipmentFeatures(Equipment equipment, List<SensorData> sensorDataList) {
        // 设备运行天数
        Integer runningDays = null;
        if (equipment.getPurchaseDate() != null) {
            runningDays = (int) ChronoUnit.DAYS.between(equipment.getPurchaseDate(), LocalDateTime.now());
        }

        // 历史故障次数
        Integer historicalFaults = equipment.getFaultCount() != null ? equipment.getFaultCount() : 0;

        // 最近30天故障次数
        LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);
        Integer recentFaults30d = countRecentFaults(equipment.getId(), thirtyDaysAgo);

        // 传感器统计
        Set<String> sensorTypes = new HashSet<>();
        int abnormalCount = 0;
        for (SensorData data : sensorDataList) {
            sensorTypes.add(data.getSensorType());
            if (Boolean.TRUE.equals(data.getIsAbnormal())) {
                abnormalCount++;
            }
        }

        return EquipmentFeatures.builder()
                .runningDays(runningDays)
                .historicalFaults(historicalFaults)
                .recentFaults30d(recentFaults30d)
                .daysSinceLastMaintenance(null) // TODO: 从维护记录计算
                .healthScore(null) // TODO: 从传感器健康分数计算
                .sensorCount(sensorTypes.size())
                .abnormalSensorCount(abnormalCount)
                .build();
    }

    /**
     * 计算均值
     */
    private Double calculateMean(double[] values) {
        if (values == null || values.length == 0) return null;
        return Arrays.stream(values).average().orElse(0);
    }

    /**
     * 计算标准差
     */
    private Double calculateStd(double[] values, Double mean) {
        if (values == null || values.length < 2 || mean == null) return null;
        double variance = Arrays.stream(values)
                .map(v -> Math.pow(v - mean, 2))
                .average().orElse(0);
        return Math.sqrt(variance);
    }

    /**
     * 计算趋势斜率（线性回归）
     */
    private Double calculateTrendSlope(List<SensorData> dataList) {
        if (dataList == null || dataList.size() < 2) return 0.0;

        int n = dataList.size();
        double sumX = 0, sumY = 0, sumXY = 0, sumX2 = 0;

        for (int i = 0; i < n; i++) {
            double x = i;
            double y = dataList.get(i).getValue();
            sumX += x;
            sumY += y;
            sumXY += x * y;
            sumX2 += x * x;
        }

        double denominator = n * sumX2 - sumX * sumX;
        if (Math.abs(denominator) < 1e-10) return 0.0;

        return (n * sumXY - sumX * sumY) / denominator;
    }

    /**
     * 判断趋势方向
     */
    private String determineTrendDirection(Double slope, FeatureThresholds thresholds) {
        if (slope == null) return "stable";
        if (slope > thresholds.getTrendRisingThreshold()) return "rising";
        if (slope < thresholds.getTrendFallingThreshold()) return "falling";
        return "stable";
    }

    /**
     * 统计最近故障次数
     */
    private Integer countRecentFaults(UUID equipmentId, LocalDateTime since) {
        String sql = "SELECT COUNT(*) FROM fault_case WHERE equipment_id = ? AND created_at >= ?";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, equipmentId, since);
        return count != null ? count : 0;
    }

    /**
     * 批量提取多设备特征（用于批量预测）
     */
    public List<SensorFeaturesDTO> extractFeaturesBatch(List<UUID> equipmentIds) {
        List<SensorFeaturesDTO> results = new ArrayList<>();
        for (UUID equipmentId : equipmentIds) {
            try {
                SensorFeaturesDTO features = extractFeatures(equipmentId);
                if (features != null) {
                    results.add(features);
                }
            } catch (Exception e) {
                log.error("提取设备特征失败: {}", equipmentId, e);
            }
        }
        return results;
    }

    /**
     * 将特征转换为模型输入向量
     */
    public double[] toFeatureVector(SensorFeaturesDTO features) {
        List<Double> featureList = new ArrayList<>();

        // 遍历传感器特征
        if (features.getSensorFeatures() != null) {
            for (SingleSensorFeatures sensor : features.getSensorFeatures().values()) {
                if (sensor.getCurrentValue() != null) featureList.add(sensor.getCurrentValue());
                if (sensor.getMean1h() != null) featureList.add(sensor.getMean1h());
                if (sensor.getStd1h() != null) featureList.add(sensor.getStd1h());
                if (sensor.getTrendSlope() != null) featureList.add(sensor.getTrendSlope());
                if (sensor.getDistanceToMaxRatio() != null) featureList.add(sensor.getDistanceToMaxRatio());
            }
        }

        // 设备级特征
        EquipmentFeatures equip = features.getEquipmentFeatures();
        if (equip != null) {
            if (equip.getRunningDays() != null) featureList.add(equip.getRunningDays().doubleValue());
            if (equip.getHistoricalFaults() != null) featureList.add(equip.getHistoricalFaults().doubleValue());
            if (equip.getRecentFaults30d() != null) featureList.add(equip.getRecentFaults30d().doubleValue());
            if (equip.getHealthScore() != null) featureList.add(equip.getHealthScore().doubleValue());
        }

        return featureList.stream().mapToDouble(Double::doubleValue).toArray();
    }
}
