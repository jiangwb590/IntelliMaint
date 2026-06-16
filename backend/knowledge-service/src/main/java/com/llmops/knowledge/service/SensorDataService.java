package com.llmops.knowledge.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.knowledge.dto.SensorDataDTO;
import com.llmops.knowledge.entity.Equipment;
import com.llmops.knowledge.entity.SensorData;
import com.llmops.knowledge.repository.EquipmentRepository;
import com.llmops.knowledge.repository.SensorDataRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class SensorDataService {

    private final SensorDataRepository sensorDataRepository;
    private final EquipmentRepository equipmentRepository;
    private final ObjectMapper objectMapper;

    /**
     * 接收单条传感器数据
     */
    @Transactional
    public SensorData receiveSensorData(UUID workspaceId, SensorDataDTO dto) {
        // 解析设备ID（设备不存在时不报错）
        UUID equipmentId = resolveEquipmentId(workspaceId, dto.getEquipmentId(), dto.getEquipmentCode());
        
        // 获取设备编码
        String equipmentCode = dto.getEquipmentCode();
        if (equipmentId != null) {
            Equipment equipment = equipmentRepository.findById(equipmentId).orElse(null);
            if (equipment != null) {
                equipmentCode = equipment.getEquipmentCode();
            }
        } else {
            // 设备不存在时，使用DTO中的编码作为标识
            log.warn("设备不存在，使用设备编码作为标识: {}", equipmentCode);
        }

        // 检查是否异常
        boolean isAbnormal = checkAbnormal(dto.getValue(), dto.getThresholdMin(), dto.getThresholdMax());

        // 构建实体（equipmentId可以为null）
        SensorData sensorData = SensorData.builder()
                .workspaceId(workspaceId)
                .equipmentId(equipmentId)
                .equipmentCode(equipmentCode)
                .sensorCode(dto.getSensorCode())
                .sensorName(dto.getSensorName())
                .sensorType(dto.getSensorType())
                .value(dto.getValue())
                .unit(dto.getUnit())
                .timestamp(dto.getTimestamp() != null ? dto.getTimestamp() : LocalDateTime.now())
                .dataSource(dto.getDataSource() != null ? dto.getDataSource() : "API")
                .thresholdMin(dto.getThresholdMin())
                .thresholdMax(dto.getThresholdMax())
                .isAbnormal(isAbnormal)
                .rawData(serializeExtraData(dto.getExtraData()))
                .build();

        SensorData saved = sensorDataRepository.save(sensorData);
        
        if (isAbnormal) {
            log.warn("传感器数据异常: equipment={}, type={}, value={}, threshold=[{}, {}]",
                    equipmentCode, dto.getSensorType(), dto.getValue(),
                    dto.getThresholdMin(), dto.getThresholdMax());
        }

        return saved;
    }

    /**
     * 批量接收传感器数据
     */
    @Transactional
    public List<SensorData> batchReceiveSensorData(UUID workspaceId, SensorDataDTO.BatchSensorDataDTO batchDTO) {
        List<SensorData> results = new ArrayList<>();
        
        for (SensorDataDTO dto : batchDTO.getSensors()) {
            try {
                // 补充设备信息
                if (dto.getEquipmentCode() == null && batchDTO.getEquipment() != null) {
                    dto.setEquipmentCode(batchDTO.getEquipment());
                }
                if (dto.getDataSource() == null && batchDTO.getDataSource() != null) {
                    dto.setDataSource(batchDTO.getDataSource());
                }
                
                SensorData data = receiveSensorData(workspaceId, dto);
                results.add(data);
            } catch (Exception e) {
                log.error("接收传感器数据失败: sensor={}, error={}", dto.getSensorCode(), e.getMessage());
            }
        }
        
        return results;
    }

    /**
     * 获取设备最新传感器数据
     */
    public List<SensorData> getLatestSensorData(UUID equipmentId) {
        return sensorDataRepository.findLatestByEquipmentIdGroupByType(equipmentId);
    }

    /**
     * 获取设备传感器历史数据
     */
    public List<SensorData> getSensorDataHistory(UUID equipmentId, LocalDateTime start, LocalDateTime end) {
        return sensorDataRepository.findByEquipmentIdAndTimestampBetweenOrderByTimestampDesc(
                equipmentId, start, end);
    }

    /**
     * 获取工作空间异常数据
     */
    public List<SensorData> getAbnormalData(UUID workspaceId, Integer hours) {
        LocalDateTime startTime = LocalDateTime.now().minusHours(hours != null ? hours : 24);
        return sensorDataRepository.findRecentAbnormalByWorkspaceId(workspaceId, startTime);
    }

    /**
     * 计算设备健康指数
     * 基于最近的传感器数据进行综合评分
     */
    public EquipmentHealthScore calculateHealthScore(UUID equipmentId) {
        List<SensorData> latestData = sensorDataRepository.findLatestByEquipmentIdGroupByType(equipmentId);
        
        if (latestData.isEmpty()) {
            return EquipmentHealthScore.builder()
                    .score(null)
                    .status("NO_DATA")
                    .message("暂无传感器数据")
                    .build();
        }

        double totalScore = 0;
        int weightSum = 0;
        List<SensorHealthInfo> sensorInfos = new ArrayList<>();
        int abnormalCount = 0;

        for (SensorData data : latestData) {
            int weight = getSensorWeight(data.getSensorType());
            double sensorScore = calculateSensorScore(data);
            
            totalScore += sensorScore * weight;
            weightSum += weight;

            if (Boolean.TRUE.equals(data.getIsAbnormal())) {
                abnormalCount++;
            }

            sensorInfos.add(SensorHealthInfo.builder()
                    .sensorType(data.getSensorType())
                    .sensorName(data.getSensorName())
                    .value(data.getValue())
                    .unit(data.getUnit())
                    .score(sensorScore)
                    .isAbnormal(data.getIsAbnormal())
                    .timestamp(data.getTimestamp())
                    .build());
        }

        int finalScore = weightSum > 0 ? (int) (totalScore / weightSum) : 0;
        String status = determineHealthStatus(finalScore, abnormalCount);

        return EquipmentHealthScore.builder()
                .score(finalScore)
                .status(status)
                .abnormalCount(abnormalCount)
                .sensorCount(latestData.size())
                .sensorDetails(sensorInfos)
                .message(getHealthMessage(status, abnormalCount))
                .build();
    }

    /**
     * 解析设备ID
     */
    private UUID resolveEquipmentId(UUID workspaceId, String equipmentId, String equipmentCode) {
        // 优先使用设备ID
        if (equipmentId != null && !equipmentId.isEmpty()) {
            try {
                UUID id = UUID.fromString(equipmentId);
                if (equipmentRepository.findByIdAndWorkspaceId(id, workspaceId).isPresent()) {
                    return id;
                }
            } catch (IllegalArgumentException ignored) {
            }
        }

        // 使用设备编码查找
        if (equipmentCode != null && !equipmentCode.isEmpty()) {
            return equipmentRepository.findByEquipmentCodeAndWorkspaceId(equipmentCode, workspaceId)
                    .map(Equipment::getId)
                    .orElse(null);
        }

        return null;
    }

    /**
     * 检查数值是否异常
     */
    private boolean checkAbnormal(Double value, Double thresholdMin, Double thresholdMax) {
        if (value == null) return false;
        if (thresholdMin != null && value < thresholdMin) return true;
        if (thresholdMax != null && value > thresholdMax) return true;
        return false;
    }

    /**
     * 获取传感器权重
     */
    private int getSensorWeight(String sensorType) {
        return switch (sensorType) {
            case "TEMPERATURE", "VIBRATION" -> 3;  // 温度和振动权重较高
            case "PRESSURE", "CURRENT" -> 2;
            default -> 1;
        };
    }

    /**
     * 计算单个传感器评分
     */
    private double calculateSensorScore(SensorData data) {
        if (Boolean.TRUE.equals(data.getIsAbnormal())) {
            return 50;  // 异常数据基础分50
        }

        // 根据阈值计算分数
        Double min = data.getThresholdMin();
        Double max = data.getThresholdMax();
        Double value = data.getValue();

        if (min == null || max == null) {
            return 85;  // 无阈值默认85分
        }

        // 计算在阈值范围内的位置
        double range = max - min;
        double mid = (max + min) / 2;
        double deviation = Math.abs(value - mid) / (range / 2);

        // 偏离中心越远分数越低
        return Math.max(0, 100 - deviation * 30);
    }

    /**
     * 确定健康状态
     */
    private String determineHealthStatus(int score, int abnormalCount) {
        if (abnormalCount > 0) {
            return "WARNING";
        }
        if (score >= 90) return "EXCELLENT";
        if (score >= 75) return "GOOD";
        if (score >= 60) return "NORMAL";
        return "ATTENTION";
    }

    /**
     * 获取健康状态说明
     */
    private String getHealthMessage(String status, int abnormalCount) {
        return switch (status) {
            case "EXCELLENT" -> "设备运行状态优秀";
            case "GOOD" -> "设备运行状态良好";
            case "NORMAL" -> "设备运行状态正常";
            case "WARNING" -> "设备存在" + abnormalCount + "项异常指标，请关注";
            case "ATTENTION" -> "设备健康指数偏低，建议检修";
            default -> "暂无数据";
        };
    }

    /**
     * 序列化额外数据
     */
    private String serializeExtraData(Map<String, Object> extraData) {
        if (extraData == null || extraData.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(extraData);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    /**
     * 设备健康评分结果
     */
    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class EquipmentHealthScore {
        private Integer score;
        private String status;
        private Integer abnormalCount;
        private Integer sensorCount;
        private List<SensorHealthInfo> sensorDetails;
        private String message;
    }

    /**
     * 传感器健康信息
     */
    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class SensorHealthInfo {
        private String sensorType;
        private String sensorName;
        private Double value;
        private String unit;
        private Double score;
        private Boolean isAbnormal;
        private LocalDateTime timestamp;
    }
}
