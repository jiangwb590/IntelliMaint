package com.llmops.integration.service;

import com.llmops.common.feign.EquipmentSensorClient;
import com.llmops.integration.dto.DigitalTwinDTO;
import com.llmops.integration.entity.SensorPositionConfigEntity;
import com.llmops.integration.repository.SensorPositionConfigRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 设备数字孪生服务
 * 聚合传感器位置配置 + 实时传感器读数 + 健康评分
 */
@Slf4j
@Service
public class DigitalTwinService {

    private final SensorPositionConfigRepository positionRepository;
    private final EquipmentSensorClient equipmentSensorClient;
    private final DigitalTwinService self;

    public DigitalTwinService(SensorPositionConfigRepository positionRepository,
                              EquipmentSensorClient equipmentSensorClient,
                              @Lazy DigitalTwinService self) {
        this.positionRepository = positionRepository;
        this.equipmentSensorClient = equipmentSensorClient;
        this.self = self;
    }

    /**
     * 获取设备数字孪生视图数据
     */
    public DigitalTwinDTO.TwinViewData getTwinView(UUID equipmentId, String workspaceId) {
        // 1. 获取设备基本信息（提前获取，用于判断设备类型）
        String equipmentName = "";
        String equipmentCode = "";
        try {
            var equipResponse = equipmentSensorClient.getEquipment(equipmentId);
            if (equipResponse != null && equipResponse.getData() != null) {
                Map<String, Object> equip = equipResponse.getData();
                equipmentName = String.valueOf(equip.getOrDefault("name", ""));
                equipmentCode = String.valueOf(equip.getOrDefault("equipmentCode", ""));
            }
        } catch (Exception e) {
            log.warn("获取设备信息失败: {}", e.getMessage());
        }

        // 2. 获取传感器位置配置
        String equipType = detectEquipmentType(equipmentName);
        List<SensorPositionConfigEntity> positions = positionRepository
                .findByEquipmentIdOrderBySortOrderAsc(equipmentId);

        // 3. 如果没有位置配置，或者已有位置的区域名称与设备类型不匹配，则重新生成
        if (positions.isEmpty()) {
            positions = self.regeneratePositions(equipmentId, workspaceId, equipType);
        } else if (!isZoneCompatible(positions, equipType)) {
            log.info("设备[{}]的区域位置配置与设备类型[{}]不匹配，重新生成", equipmentName, equipType);
            positions = self.regeneratePositions(equipmentId, workspaceId, equipType);
        }

        // 4. 获取传感器实时数据
        List<EquipmentSensorClient.SensorReading> sensorReadings = Collections.emptyList();
        try {
            var response = equipmentSensorClient.getLatestSensorData(equipmentId);
            if (response != null && response.getData() != null) {
                sensorReadings = response.getData();
            }
        } catch (Exception e) {
            log.warn("获取传感器实时数据失败，使用空数据: {}", e.getMessage());
        }

        // 5. 获取健康评分
        Double healthScore = null;
        String healthStatus = "UNKNOWN";
        try {
            var healthResponse = equipmentSensorClient.getEquipmentHealthScore(equipmentId);
            if (healthResponse != null && healthResponse.getData() != null) {
                var health = healthResponse.getData();
                healthScore = health.score();
                healthStatus = health.status();
            }
        } catch (Exception e) {
            log.warn("获取健康评分失败: {}", e.getMessage());
        }

        // 6. 合并位置 + 读数
        Map<String, EquipmentSensorClient.SensorReading> readingMap = sensorReadings.stream()
                .collect(Collectors.toMap(
                        EquipmentSensorClient.SensorReading::sensorCode,
                        r -> r,
                        (a, b) -> a
                ));

        List<DigitalTwinDTO.SensorReadingWithPosition> sensors = positions.stream()
                .map(pos -> {
                    EquipmentSensorClient.SensorReading reading = readingMap.get(pos.getSensorCode());
                    return DigitalTwinDTO.SensorReadingWithPosition.builder()
                            .sensorCode(pos.getSensorCode())
                            .sensorName(pos.getSensorName() != null ? pos.getSensorName() :
                                    (reading != null ? reading.sensorName() : pos.getSensorCode()))
                            .sensorType(pos.getSensorType() != null ? pos.getSensorType() :
                                    (reading != null ? reading.sensorType() : "CUSTOM"))
                            .value(reading != null ? reading.value() : null)
                            .unit(reading != null ? reading.unit() : "")
                            .thresholdMin(reading != null ? reading.thresholdMin() : null)
                            .thresholdMax(reading != null ? reading.thresholdMax() : null)
                            .isAbnormal(reading != null ? reading.isAbnormal() : false)
                            .positionX(pos.getPositionX())
                            .positionY(pos.getPositionY())
                            .zoneName(pos.getZoneName())
                            .displayRadius(pos.getDisplayRadius())
                            .build();
                })
                .collect(Collectors.toList());

        // 7. 计算区域汇总
        List<DigitalTwinDTO.ZoneSummary> zones = calculateZoneSummaries(sensors);

        return DigitalTwinDTO.TwinViewData.builder()
                .equipmentId(equipmentId)
                .equipmentName(equipmentName)
                .equipmentCode(equipmentCode)
                .healthScore(healthScore)
                .healthStatus(healthStatus)
                .sensors(sensors)
                .zones(zones)
                .build();
    }

    /**
     * 获取传感器位置配置列表
     */
    public List<DigitalTwinDTO.SensorPosition> getSensorPositions(UUID equipmentId) {
        return positionRepository.findByEquipmentIdOrderBySortOrderAsc(equipmentId)
                .stream()
                .map(this::toPositionDTO)
                .collect(Collectors.toList());
    }

    /**
     * 批量设置传感器位置
     */
    @Transactional
    public List<DigitalTwinDTO.SensorPosition> batchSetPositions(
            UUID workspaceId, DigitalTwinDTO.BatchPositionRequest request) {
        positionRepository.deleteByEquipmentId(request.getEquipmentId());

        List<SensorPositionConfigEntity> entities = request.getPositions().stream()
                .map(pos -> SensorPositionConfigEntity.builder()
                        .workspaceId(workspaceId)
                        .equipmentId(request.getEquipmentId())
                        .sensorCode(pos.getSensorCode())
                        .sensorName(pos.getSensorName())
                        .sensorType(pos.getSensorType())
                        .positionX(pos.getPositionX())
                        .positionY(pos.getPositionY())
                        .zoneName(pos.getZoneName())
                        .displayRadius(pos.getDisplayRadius() != null ? pos.getDisplayRadius() : 16)
                        .sortOrder(pos.getSortOrder())
                        .build())
                .collect(Collectors.toList());

        entities = positionRepository.saveAll(entities);
        return entities.stream().map(this::toPositionDTO).collect(Collectors.toList());
    }

    // ==================== 私有方法 ====================

    /**
     * 根据设备名称推断设备类型
     */
    private String detectEquipmentType(String name) {
        if (name == null) return "generic";
        String n = name.toLowerCase();
        if (n.contains("数控") || n.contains("cnc") || n.contains("机床") || n.contains("加工中心")) {
            return "cnc";
        }
        if (n.contains("泵") || n.contains("pump") || n.contains("压缩机") || n.contains("风机") || n.contains("fan")) {
            return "pump";
        }
        return "generic";
    }

    /**
     * 重新生成位置配置（带事务，先删旧数据再生成新的）
     */
    @Transactional
    public List<SensorPositionConfigEntity> regeneratePositions(UUID equipmentId, String workspaceId, String equipType) {
        positionRepository.deleteByEquipmentId(equipmentId);
        return generateDefaultPositions(equipmentId, workspaceId, equipType);
    }

    /**
     * 生成默认传感器位置（映射到设备2D结构图对应部件区域）
     * 根据设备类型使用不同的区域映射，确保与前端SVG结构图匹配
     */
    private List<SensorPositionConfigEntity> generateDefaultPositions(
            UUID equipmentId, String workspaceId, String equipType) {
        // 获取传感器列表
        List<EquipmentSensorClient.SensorReading> readings = Collections.emptyList();
        try {
            var response = equipmentSensorClient.getLatestSensorData(equipmentId);
            if (response != null && response.getData() != null) {
                readings = response.getData();
            }
        } catch (Exception e) {
            log.warn("获取传感器列表失败: {}", e.getMessage());
        }

        if (readings.isEmpty()) {
            return Collections.emptyList();
        }

        // 根据设备类型选择区域位置映射（坐标百分比对应前端SVG viewBox 800x460）
        List<ZonePosition> zonePositions = switch (equipType) {
            case "pump" -> List.of(
                    // 离心泵SVG区域: 电机(左x:8-33%,y:22-80%), 联轴器(x:33-40%,y:47-58%),
                    // 泵体(右x:40-75%,y:27-80%), 密封(x:39-42%,y:48-57%),
                    // 轴承(x:39-47%,y:72-80%), 进口管路(左下x:10-40%,y:72-80%),
                    // 出口管路(顶x:55-60%,y:12-27%), 底座(x:8-93%,y:83-95%)
                    new ZonePosition("电机", 18.0, 40.0),
                    new ZonePosition("电机", 25.0, 55.0),
                    new ZonePosition("联轴器", 36.0, 50.0),
                    new ZonePosition("泵体", 55.0, 50.0),
                    new ZonePosition("泵体", 62.0, 42.0),
                    new ZonePosition("密封", 40.0, 50.0),
                    new ZonePosition("轴承", 42.0, 74.0),
                    new ZonePosition("进口管路", 22.0, 72.0),
                    new ZonePosition("出口管路", 57.0, 20.0),
                    new ZonePosition("底座", 50.0, 88.0)
            );
            case "cnc" -> List.of(
                    // CNC机床SVG区域: 主轴(左x:8-37%,y:18-60%), 电机(x:39-51%,y:18-38%),
                    // 液压系统(x:65-88%,y:18-40%), 控制柜(x:65-88%,y:48-82%),
                    // 工作台(x:22-55%,y:65-80%), 冷却系统(x:65-80%,y:85-100%),
                    // 底座(x:5-95%,y:83-98%), 排屑器(x:8-22%,y:83-98%)
                    new ZonePosition("主轴", 22.0, 28.0),
                    new ZonePosition("主轴", 28.0, 42.0),
                    new ZonePosition("电机", 42.0, 26.0),
                    new ZonePosition("液压系统", 70.0, 24.0),
                    new ZonePosition("液压系统", 78.0, 32.0),
                    new ZonePosition("控制柜", 70.0, 58.0),
                    new ZonePosition("控制柜", 82.0, 65.0),
                    new ZonePosition("工作台", 35.0, 72.0),
                    new ZonePosition("工作台", 28.0, 78.0),
                    new ZonePosition("冷却系统", 72.0, 88.0),
                    new ZonePosition("底座", 40.0, 90.0),
                    new ZonePosition("排屑器", 12.0, 88.0)
            );
            default -> List.of(
                    // 通用设备SVG区域: 驱动(左上x:15-38%,y:27-50%), 传动(x:38-48%,y:38-44%),
                    // 工作(中x:48-73%,y:27-50%), 控制(右下x:53-85%,y:62-85%),
                    // 底座(x:13-88%,y:90-98%)
                    new ZonePosition("驱动", 22.0, 35.0),
                    new ZonePosition("传动", 40.0, 38.0),
                    new ZonePosition("工作", 58.0, 35.0),
                    new ZonePosition("控制", 68.0, 68.0),
                    new ZonePosition("控制", 78.0, 75.0),
                    new ZonePosition("底座", 50.0, 92.0)
            );
        };

        List<SensorPositionConfigEntity> positions = new ArrayList<>();
        for (int i = 0; i < readings.size(); i++) {
            EquipmentSensorClient.SensorReading r = readings.get(i);

            // 根据传感器类型和设备类型推断区域和位置
            ZonePosition zp = inferZonePosition(r.sensorType(), i, equipType, zonePositions);

            SensorPositionConfigEntity pos = SensorPositionConfigEntity.builder()
                    .workspaceId(UUID.fromString(workspaceId))
                    .equipmentId(equipmentId)
                    .sensorCode(r.sensorCode())
                    .sensorName(r.sensorName())
                    .sensorType(r.sensorType())
                    .positionX(zp.x)
                    .positionY(zp.y)
                    .zoneName(zp.zoneName)
                    .displayRadius(14)
                    .sortOrder(i)
                    .build();
            positions.add(pos);
        }

        return positionRepository.saveAll(positions);
    }

    /**
     * 根据传感器类型和设备类型推断其所在区域和位置
     */
    private ZonePosition inferZonePosition(String sensorType, int index,
                                           String equipType, List<ZonePosition> zonePositions) {
        if ("pump".equals(equipType)) {
            // 离心泵区域映射
            return switch (sensorType) {
                case "TEMPERATURE" -> new ZonePosition("电机", 18.0 + (index % 3) * 7, 38.0 + (index % 2) * 14);
                case "VIBRATION" -> new ZonePosition("泵体", 50.0 + (index % 3) * 7, 45.0 + (index % 2) * 10);
                case "PRESSURE" -> new ZonePosition("进口管路", 22.0 + (index % 2) * 8, 70.0 + (index % 2) * 4);
                case "VOLTAGE", "CURRENT" -> new ZonePosition("电机", 15.0 + (index % 2) * 10, 35.0 + (index % 2) * 16);
                case "SPEED" -> new ZonePosition("联轴器", 36.0, 50.0);
                case "FLOW" -> new ZonePosition("出口管路", 57.0, 20.0);
                default -> zonePositions.get(index % zonePositions.size());
            };
        } else if ("cnc".equals(equipType)) {
            // CNC机床区域映射
            return switch (sensorType) {
                case "TEMPERATURE" -> zonePositions.get(Math.min(index % 3, 2));
                case "VIBRATION" -> new ZonePosition("主轴", 24.0 + (index % 3) * 5, 30.0 + (index % 2) * 12);
                case "PRESSURE" -> new ZonePosition("液压系统", 72.0 + (index % 2) * 6, 22.0 + (index % 3) * 6);
                case "VOLTAGE", "CURRENT" -> new ZonePosition("控制柜", 68.0 + (index % 3) * 6, 55.0 + (index % 2) * 10);
                case "SPEED" -> new ZonePosition("主轴", 26.0, 48.0);
                case "FLOW" -> new ZonePosition("冷却系统", 72.0, 88.0);
                default -> zonePositions.get(index % zonePositions.size());
            };
        } else {
            // 通用设备区域映射
            return switch (sensorType) {
                case "TEMPERATURE", "VIBRATION" -> new ZonePosition("驱动", 22.0 + (index % 3) * 5, 33.0 + (index % 2) * 8);
                case "PRESSURE", "FLOW" -> new ZonePosition("工作", 55.0 + (index % 2) * 8, 33.0 + (index % 2) * 8);
                case "VOLTAGE", "CURRENT" -> new ZonePosition("控制", 68.0 + (index % 3) * 5, 65.0 + (index % 2) * 8);
                case "SPEED" -> new ZonePosition("传动", 40.0, 38.0);
                default -> zonePositions.get(index % zonePositions.size());
            };
        }
    }

    /** 区域位置辅助类 */
    private record ZonePosition(String zoneName, double x, double y) {}

    /** 各设备类型的合法区域名称 */
    private static final Map<String, Set<String>> VALID_ZONES = Map.of(
            "pump", Set.of("电机", "联轴器", "泵体", "密封", "轴承", "进口管路", "出口管路", "底座"),
            "cnc", Set.of("主轴", "电机", "液压系统", "控制柜", "工作台", "冷却系统", "底座", "排屑器"),
            "generic", Set.of("驱动", "传动", "工作", "控制", "底座", "进口", "出口")
    );

    /**
     * 检查已有位置配置的区域名称是否与设备类型兼容
     * 如果旧数据是用其他设备类型的区域生成的，则不兼容，需要重新生成
     */
    private boolean isZoneCompatible(List<SensorPositionConfigEntity> positions, String equipType) {
        Set<String> validZoneNames = VALID_ZONES.getOrDefault(equipType, Set.of());
        if (validZoneNames.isEmpty()) return true;
        for (SensorPositionConfigEntity pos : positions) {
            String zone = pos.getZoneName();
            if (zone != null && !zone.isEmpty() && !validZoneNames.contains(zone)) {
                return false;
            }
        }
        return true;
    }

    /**
     * 计算各区域汇总
     */
    private List<DigitalTwinDTO.ZoneSummary> calculateZoneSummaries(
            List<DigitalTwinDTO.SensorReadingWithPosition> sensors) {
        Map<String, List<DigitalTwinDTO.SensorReadingWithPosition>> zoneGroups = sensors.stream()
                .filter(s -> s.getZoneName() != null && !s.getZoneName().isEmpty())
                .collect(Collectors.groupingBy(DigitalTwinDTO.SensorReadingWithPosition::getZoneName));

        List<DigitalTwinDTO.ZoneSummary> zones = new ArrayList<>();
        for (Map.Entry<String, List<DigitalTwinDTO.SensorReadingWithPosition>> entry : zoneGroups.entrySet()) {
            List<DigitalTwinDTO.SensorReadingWithPosition> zoneSensors = entry.getValue();
            int abnormalCount = (int) zoneSensors.stream().filter(s -> Boolean.TRUE.equals(s.getIsAbnormal())).count();
            double avgValue = zoneSensors.stream()
                    .filter(s -> s.getValue() != null)
                    .mapToDouble(DigitalTwinDTO.SensorReadingWithPosition::getValue)
                    .average().orElse(0.0);

            String status;
            if (abnormalCount > 0) {
                status = abnormalCount >= zoneSensors.size() / 2.0 ? "CRITICAL" : "WARNING";
            } else {
                status = "NORMAL";
            }

            zones.add(DigitalTwinDTO.ZoneSummary.builder()
                    .zoneName(entry.getKey())
                    .sensorCount(zoneSensors.size())
                    .abnormalCount(abnormalCount)
                    .avgValue(avgValue)
                    .status(status)
                    .build());
        }

        return zones;
    }

    /**
     * Entity转DTO
     */
    private DigitalTwinDTO.SensorPosition toPositionDTO(SensorPositionConfigEntity entity) {
        return DigitalTwinDTO.SensorPosition.builder()
                .id(entity.getId())
                .sensorCode(entity.getSensorCode())
                .sensorName(entity.getSensorName())
                .sensorType(entity.getSensorType())
                .positionX(entity.getPositionX())
                .positionY(entity.getPositionY())
                .zoneName(entity.getZoneName())
                .displayRadius(entity.getDisplayRadius())
                .sortOrder(entity.getSortOrder())
                .build();
    }
}
