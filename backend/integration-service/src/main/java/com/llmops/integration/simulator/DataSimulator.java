package com.llmops.integration.simulator;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 模拟数据生成器
 * 
 * 生成模拟的设备运行数据，用于测试和演示
 */
@Slf4j
@Service
public class DataSimulator {

    // 存储设备配置
    private final Map<UUID, SimulatedEquipmentConfig> equipmentConfigs = new ConcurrentHashMap<>();
    
    // 存储最新的数据点
    private final Map<UUID, SimulatedDataPoint> latestDataPoints = new ConcurrentHashMap<>();
    
    // 设备故障状态
    private final Map<UUID, Boolean> faultStates = new ConcurrentHashMap<>();
    
    // 告警计数
    private final Map<UUID, Integer> alarmCounts = new ConcurrentHashMap<>();
    
    // 随机数生成器
    private final Random random = new Random();

    /**
     * 初始化模拟设备
     */
    public void initializeEquipments() {
        if (!equipmentConfigs.isEmpty()) {
            return;
        }
        
        // 创建一组模拟设备
        List<SimulatedEquipmentConfig> configs = Arrays.asList(
                // 数控机床
                SimulatedEquipmentConfig.cnc("CNC-001", "数控车床-A01", "加工车间-A区"),
                SimulatedEquipmentConfig.cnc("CNC-002", "数控铣床-B02", "加工车间-B区"),
                SimulatedEquipmentConfig.cnc("CNC-003", "五轴加工中心-C01", "加工车间-C区"),
                
                // 工业机器人
                SimulatedEquipmentConfig.robot("ROBOT-001", "焊接机器人-1号", "焊接车间-1线"),
                SimulatedEquipmentConfig.robot("ROBOT-002", "搬运机器人-2号", "总装车间-2线"),
                SimulatedEquipmentConfig.robot("ROBOT-003", "喷涂机器人-3号", "涂装车间"),
                
                // 液压冲床
                SimulatedEquipmentConfig.press("PRESS-001", "液压冲床-100T", "冲压车间-1线"),
                SimulatedEquipmentConfig.press("PRESS-002", "液压机-200T", "冲压车间-2线"),
                
                // 泵类设备
                SimulatedEquipmentConfig.pump("PUMP-001", "冷却水泵-1号", "动力车间"),
                SimulatedEquipmentConfig.pump("PUMP-002", "液压泵站-主泵", "液压站"),
                SimulatedEquipmentConfig.pump("PUMP-003", "润滑油泵-备用", "润滑站")
        );
        
        for (SimulatedEquipmentConfig config : configs) {
            equipmentConfigs.put(config.getId(), config);
            faultStates.put(config.getId(), false);
            alarmCounts.put(config.getId(), 0);
        }
        
        log.info("[DataSimulator] Initialized {} simulated equipments", equipmentConfigs.size());
    }

    /**
     * 生成单个设备的数据点
     */
    public SimulatedDataPoint generateDataPoint(UUID equipmentId) {
        SimulatedEquipmentConfig config = equipmentConfigs.get(equipmentId);
        if (config == null) {
            return null;
        }
        
        return generateDataPoint(config);
    }

    /**
     * 生成单个设备的数据点
     */
    public SimulatedDataPoint generateDataPoint(SimulatedEquipmentConfig config) {
        LocalDateTime now = LocalDateTime.now();
        boolean isFaulty = faultStates.getOrDefault(config.getId(), false);
        
        // 基础值 + 随机波动
        double temperature = config.getBaseTemperature() + 
                (random.nextGaussian() * config.getTemperatureVariance());
        
        double vibration = config.getBaseVibration() + 
                (random.nextGaussian() * config.getVibrationVariance());
        
        // 根据设备类型生成其他指标
        double rpm = 0;
        double power = 0;
        double pressure = 0;
        double loadRate = 0.5 + random.nextDouble() * 0.4;
        double efficiency = 0.85 + random.nextDouble() * 0.1;
        double current = 0;
        
        switch (config.getType()) {
            case "CNC":
                rpm = config.getRatedRpm() * (0.7 + random.nextDouble() * 0.3);
                power = config.getRatedPower() * loadRate * (0.9 + random.nextDouble() * 0.2);
                current = power * 1000 / 380 / Math.sqrt(3); // 三相电流估算
                break;
            case "ROBOT":
                power = config.getRatedPower() * (0.3 + random.nextDouble() * 0.5);
                current = power * 1000 / 220;
                break;
            case "PRESS":
                pressure = 15 + random.nextDouble() * 10; // MPa
                power = config.getRatedPower() * loadRate;
                break;
            case "PUMP":
                rpm = config.getRatedRpm() * (0.8 + random.nextDouble() * 0.2);
                power = config.getRatedPower() * loadRate;
                pressure = 0.3 + random.nextDouble() * 0.2; // MPa
                current = power * 1000 / 380 / Math.sqrt(3);
                break;
        }
        
        // 模拟故障状态的影响
        if (isFaulty) {
            temperature += 15 + random.nextDouble() * 10;
            vibration += 3 + random.nextDouble() * 5;
            efficiency *= 0.7;
            loadRate *= 0.5;
        }
        
        // 随机触发故障（小概率）
        if (!isFaulty && random.nextDouble() < config.getFaultProbability()) {
            faultStates.put(config.getId(), true);
            alarmCounts.merge(config.getId(), 1, Integer::sum);
            log.warn("[DataSimulator] Equipment {} entered fault state!", config.getCode());
        }
        
        // 随机恢复正常（如果之前是故障）
        if (isFaulty && random.nextDouble() < 0.1) {
            faultStates.put(config.getId(), false);
            log.info("[DataSimulator] Equipment {} recovered from fault", config.getCode());
        }
        
        // 确定健康状态
        String healthStatus = determineHealthStatus(temperature, vibration, config);
        
        SimulatedDataPoint dataPoint = SimulatedDataPoint.builder()
                .equipmentId(config.getId())
                .equipmentCode(config.getCode())
                .equipmentName(config.getName())
                .equipmentType(config.getType())
                .timestamp(now)
                .temperature(Math.round(temperature * 100) / 100.0)
                .vibration(Math.round(vibration * 100) / 100.0)
                .rpm((double) Math.round(rpm))
                .power(Math.round(power * 100) / 100.0)
                .pressure(Math.round(pressure * 100) / 100.0)
                .current(Math.round(current * 100) / 100.0)
                .loadRate(Math.round(loadRate * 100) / 100.0)
                .efficiency(Math.round(efficiency * 100) / 100.0)
                .healthStatus(healthStatus)
                .build();
        
        latestDataPoints.put(config.getId(), dataPoint);
        
        return dataPoint;
    }

    /**
     * 生成所有设备的数据点
     */
    public List<SimulatedDataPoint> generateAllDataPoints() {
        initializeEquipments();
        
        List<SimulatedDataPoint> results = new ArrayList<>();
        for (SimulatedEquipmentConfig config : equipmentConfigs.values()) {
            results.add(generateDataPoint(config));
        }
        return results;
    }

    /**
     * 获取设备配置
     */
    public SimulatedEquipmentConfig getEquipmentConfig(UUID equipmentId) {
        return equipmentConfigs.get(equipmentId);
    }

    /**
     * 获取所有设备配置
     */
    public List<SimulatedEquipmentConfig> getAllEquipmentConfigs() {
        initializeEquipments();
        return new ArrayList<>(equipmentConfigs.values());
    }

    /**
     * 获取最新数据点
     */
    public SimulatedDataPoint getLatestDataPoint(UUID equipmentId) {
        return latestDataPoints.get(equipmentId);
    }

    /**
     * 获取所有最新数据点
     */
    public List<SimulatedDataPoint> getAllLatestDataPoints() {
        return new ArrayList<>(latestDataPoints.values());
    }

    /**
     * 设置设备故障状态
     */
    public void setFaultState(UUID equipmentId, boolean faulty) {
        if (equipmentConfigs.containsKey(equipmentId)) {
            faultStates.put(equipmentId, faulty);
            log.info("[DataSimulator] Set equipment {} fault state to: {}", equipmentId, faulty);
        }
    }

    /**
     * 获取告警统计
     */
    public Map<UUID, Integer> getAlarmCounts() {
        return new HashMap<>(alarmCounts);
    }

    /**
     * 确定健康状态
     */
    private String determineHealthStatus(double temperature, double vibration, 
                                         SimulatedEquipmentConfig config) {
        // 根据温度和振动判断
        boolean tempWarning = temperature > config.getBaseTemperature() + config.getTemperatureVariance() * 2;
        boolean tempCritical = temperature > config.getBaseTemperature() + config.getTemperatureVariance() * 3;
        boolean vibWarning = vibration > config.getBaseVibration() + config.getVibrationVariance() * 2;
        boolean vibCritical = vibration > config.getBaseVibration() + config.getVibrationVariance() * 3;
        
        if (tempCritical || vibCritical) {
            return "CRITICAL";
        } else if (tempWarning || vibWarning) {
            return "WARNING";
        } else {
            return "NORMAL";
        }
    }
}
