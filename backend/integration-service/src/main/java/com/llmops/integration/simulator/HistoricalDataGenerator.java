package com.llmops.integration.simulator;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 历史数据生成器
 * 
 * 生成历史设备运行数据，用于训练预测性维护模型
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HistoricalDataGenerator {

    private final JdbcTemplate jdbcTemplate;
    private final DataSimulator dataSimulator;

    /**
     * 生成历史数据
     * 
     * @param days 生成的天数
     * @param intervalMinutes 数据采样间隔（分钟）
     * @return 生成的记录数
     */
    public int generateHistoricalData(int days, int intervalMinutes) {
        log.info("[HistoricalDataGenerator] Starting to generate {} days of data with {} min interval", 
                days, intervalMinutes);
        
        // 初始化设备
        dataSimulator.initializeEquipments();
        List<SimulatedEquipmentConfig> equipments = dataSimulator.getAllEquipmentConfigs();
        
        // 先创建设备记录
        createEquipments(equipments);
        
        // 生成历史数据
        LocalDateTime endTime = LocalDateTime.now();
        LocalDateTime startTime = endTime.minusDays(days);
        
        int totalRecords = 0;
        int totalFaults = 0;
        
        // 模拟每个时间点的数据
        for (SimulatedEquipmentConfig equipment : equipments) {
            // 随机决定这台设备的故障时间点
            List<LocalDateTime> faultTimes = generateFaultTimes(startTime, endTime, days);
            
            LocalDateTime currentTime = startTime;
            boolean isInFault = false;
            LocalDateTime faultEndTime = null;
            
            while (currentTime.isBefore(endTime)) {
                // 检查是否应该处于故障状态
                if (!isInFault && faultTimes.contains(currentTime)) {
                    isInFault = true;
                    faultEndTime = currentTime.plusHours(2 + (long)(Math.random() * 6)); // 故障持续2-8小时
                    totalFaults++;
                }
                
                if (isInFault && currentTime.isAfter(faultEndTime)) {
                    isInFault = false;
                }
                
                // 生成数据点
                Map<String, Object> dataPoint = generateHistoricalDataPoint(
                        equipment, currentTime, isInFault);
                
                // 插入数据库
                insertDataPoint(dataPoint);
                totalRecords++;
                
                currentTime = currentTime.plusMinutes(intervalMinutes);
            }
        }
        
        log.info("[HistoricalDataGenerator] Generated {} records, {} fault events for {} equipments", 
                totalRecords, totalFaults, equipments.size());
        
        return totalRecords;
    }

    /**
     * 创建设备记录
     */
    private void createEquipments(List<SimulatedEquipmentConfig> equipments) {
        String sql = """
            INSERT INTO equipment (id, equipment_code, name, model, manufacturer, location, 
                                   status, purchase_date, created_at, updated_at, workspace_id)
            VALUES (?, ?, ?, ?, ?, ?, 'normal', NOW() - INTERVAL '? years', NOW(), NOW(), 
                    '4425f619-0708-4616-8a3a-5a60eaf708f3')
            ON CONFLICT (id) DO NOTHING
            """;
        
        for (SimulatedEquipmentConfig eq : equipments) {
            try {
                jdbcTemplate.update(sql, 
                        eq.getId(), 
                        eq.getCode(), 
                        eq.getName(), 
                        eq.getType() + "-" + (100 + (int)(Math.random() * 900)),
                        getManufacturer(eq.getType()),
                        eq.getLocation(),
                        eq.getAgeYears());
            } catch (Exception e) {
                log.warn("[HistoricalDataGenerator] Failed to insert equipment {}: {}", 
                        eq.getCode(), e.getMessage());
            }
        }
    }

    /**
     * 生成故障时间点
     */
    private List<LocalDateTime> generateFaultTimes(LocalDateTime start, LocalDateTime end, int days) {
        List<LocalDateTime> faultTimes = new ArrayList<>();
        
        // 每隔几天发生一次故障
        int expectedFaults = days / 7; // 平均每周一次故障
        Random random = new Random();
        
        for (int i = 0; i < expectedFaults; i++) {
            long randomDays = (long)(random.nextDouble() * days);
            int randomHour = random.nextInt(24);
            LocalDateTime faultTime = start.plusDays(randomDays).withHour(randomHour);
            faultTimes.add(faultTime);
        }
        
        return faultTimes;
    }

    /**
     * 生成单个历史数据点
     */
    private Map<String, Object> generateHistoricalDataPoint(
            SimulatedEquipmentConfig equipment, 
            LocalDateTime timestamp, 
            boolean isInFault) {
        
        Random random = new Random();
        
        // 基础值
        double temperature = equipment.getBaseTemperature() + 
                random.nextGaussian() * equipment.getTemperatureVariance();
        double vibration = equipment.getBaseVibration() + 
                random.nextGaussian() * equipment.getVibrationVariance();
        double loadRate = 0.5 + random.nextDouble() * 0.4;
        double efficiency = 0.85 + random.nextDouble() * 0.1;
        
        // 故障状态的影响
        if (isInFault) {
            temperature += 15 + random.nextDouble() * 10;
            vibration += 3 + random.nextDouble() * 5;
            efficiency *= 0.7;
            loadRate *= 0.5;
        }
        
        Map<String, Object> dataPoint = new HashMap<>();
        dataPoint.put("equipmentId", equipment.getId());
        dataPoint.put("equipmentCode", equipment.getCode());
        dataPoint.put("timestamp", timestamp);
        dataPoint.put("temperature", Math.round(temperature * 100) / 100.0);
        dataPoint.put("vibration", Math.round(vibration * 100) / 100.0);
        dataPoint.put("loadRate", Math.round(loadRate * 100) / 100.0);
        dataPoint.put("efficiency", Math.round(efficiency * 100) / 100.0);
        dataPoint.put("healthStatus", isInFault ? "CRITICAL" : "NORMAL");
        dataPoint.put("faulty", isInFault);
        
        return dataPoint;
    }

    /**
     * 插入数据点
     */
    private void insertDataPoint(Map<String, Object> dataPoint) {
        // 这里可以插入到时序数据库或专门的设备数据表
        // 暂时记录日志
        log.debug("[HistoricalDataGenerator] Data point: {}", dataPoint);
    }

    /**
     * 获取制造商名称
     */
    private String getManufacturer(String equipmentType) {
        return switch (equipmentType) {
            case "CNC" -> List.of("DMG MORI", "MAZAK", "HAAS", "FANUC", "SIEMENS")
                    .get(new Random().nextInt(5));
            case "ROBOT" -> List.of("ABB", "KUKA", "FANUC", "YASKAWA", "UR")
                    .get(new Random().nextInt(5));
            case "PRESS" -> List.of("SCHULER", "小松", "扬力", "金方圆", "济二")
                    .get(new Random().nextInt(5));
            case "PUMP" -> List.of("GRUNDFOS", "WILO", "KSB", "南方泵业", "凯泉")
                    .get(new Random().nextInt(5));
            default -> "UNKNOWN";
        };
    }

    /**
     * 获取历史数据统计
     */
    public Map<String, Object> getDataStatistics() {
        Map<String, Object> stats = new HashMap<>();
        
        // 查询设备数量
        Integer equipmentCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM equipment", Integer.class);
        stats.put("equipmentCount", equipmentCount);
        
        // 查询故障案例数量
        Integer faultCaseCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM fault_case", Integer.class);
        stats.put("faultCaseCount", faultCaseCount);
        
        return stats;
    }
}
