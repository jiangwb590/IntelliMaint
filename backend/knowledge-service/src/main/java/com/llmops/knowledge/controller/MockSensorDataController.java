package com.llmops.knowledge.controller;

import com.llmops.common.result.Result;
import com.llmops.knowledge.entity.Equipment;
import com.llmops.knowledge.repository.EquipmentRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 模拟传感器数据API
 * 用于测试数据源适配器
 * 数据动态关联设备表中的设备
 */
@RestController
@RequestMapping("/mock")
@RequiredArgsConstructor
@Tag(name = "模拟数据", description = "模拟传感器数据API，用于测试适配器")
public class MockSensorDataController {

    private final EquipmentRepository equipmentRepository;
    private final Random random = new Random();
    
    // 默认工作空间ID（测试用）
    private static final UUID DEFAULT_WORKSPACE_ID = UUID.fromString("4425f619-0708-4616-8a3a-5a60eaf708f3");

    /**
     * 获取单个传感器数据
     */
    @GetMapping(value = "/sensor", produces = "application/json")
    @Operation(summary = "获取单个传感器数据")
    public Map<String, Object> getSingleSensor() {
        // 从设备表获取第一个设备
        List<Equipment> equipments = equipmentRepository.findByWorkspaceId(DEFAULT_WORKSPACE_ID);
        if (equipments.isEmpty()) {
            return generateDefaultSensorData("MOCK-001", "TEMPERATURE");
        }
        Equipment equipment = equipments.get(0);
        return generateSensorData(equipment, "TEMPERATURE");
    }

    /**
     * 获取所有设备的传感器数据（从设备表动态获取）
     */
    @GetMapping(value = "/sensors", produces = "application/json")
    @Operation(summary = "获取多个传感器数据")
    public List<Map<String, Object>> getMultipleSensors() {
        List<Map<String, Object>> result = new ArrayList<>();
        
        // 从设备表获取所有设备
        List<Equipment> equipments = equipmentRepository.findByWorkspaceId(DEFAULT_WORKSPACE_ID);
        
        if (equipments.isEmpty()) {
            // 如果设备表为空，返回默认数据
            result.add(generateDefaultSensorData("MOCK-001", "TEMPERATURE"));
            return result;
        }
        
        // 为每个设备生成传感器数据
        for (Equipment equipment : equipments) {
            String[] sensorTypes = getSensorTypesForEquipment(equipment);
            for (String sensorType : sensorTypes) {
                result.add(generateSensorData(equipment, sensorType));
            }
        }
        
        return result;
    }

    /**
     * 获取指定设备的传感器数据
     */
    @GetMapping(value = "/sensors/{equipmentCode}", produces = "application/json")
    @Operation(summary = "获取指定设备的传感器数据")
    public List<Map<String, Object>> getEquipmentSensors(@PathVariable String equipmentCode) {
        List<Map<String, Object>> result = new ArrayList<>();
        
        // 根据设备编码查询
        Optional<Equipment> equipmentOpt = equipmentRepository.findByEquipmentCodeAndWorkspaceId(
            equipmentCode, DEFAULT_WORKSPACE_ID);
        
        if (equipmentOpt.isEmpty()) {
            // 设备不存在，返回默认数据
            String[] sensorTypes = {"TEMPERATURE", "VIBRATION", "PRESSURE"};
            for (String type : sensorTypes) {
                result.add(generateDefaultSensorData(equipmentCode, type));
            }
            return result;
        }
        
        Equipment equipment = equipmentOpt.get();
        String[] sensorTypes = getSensorTypesForEquipment(equipment);
        for (String type : sensorTypes) {
            result.add(generateSensorData(equipment, type));
        }
        
        return result;
    }

    /**
     * 获取包含异常值的传感器数据
     */
    @GetMapping(value = "/sensors-with-alert", produces = "application/json")
    @Operation(summary = "获取包含异常值的传感器数据")
    public List<Map<String, Object>> getSensorsWithAlert() {
        List<Map<String, Object>> result = new ArrayList<>();
        
        // 获取预警和故障状态的设备
        List<Equipment> alertEquipments = equipmentRepository.findByWorkspaceIdAndStatus(
            DEFAULT_WORKSPACE_ID, "WARNING");
        List<Equipment> faultEquipments = equipmentRepository.findByWorkspaceIdAndStatus(
            DEFAULT_WORKSPACE_ID, "FAULT");
        
        // 预警设备生成异常数据
        for (Equipment equipment : alertEquipments) {
            String[] sensorTypes = getSensorTypesForEquipment(equipment);
            for (String type : sensorTypes) {
                result.add(generateSensorData(equipment, type, true)); // 强制异常
            }
        }
        
        // 故障设备生成严重异常数据
        for (Equipment equipment : faultEquipments) {
            String[] sensorTypes = getSensorTypesForEquipment(equipment);
            for (String type : sensorTypes) {
                result.add(generateSensorData(equipment, type, true));
            }
        }
        
        // 添加一些正常设备的数据作为对比
        List<Equipment> normalEquipments = equipmentRepository.findByWorkspaceIdAndStatus(
            DEFAULT_WORKSPACE_ID, "RUNNING");
        int count = 0;
        for (Equipment equipment : normalEquipments) {
            if (count >= 2) break; // 只取2个正常设备
            result.add(generateSensorData(equipment, "TEMPERATURE", false));
            count++;
        }
        
        return result;
    }

    /**
     * 根据设备类型获取对应的传感器类型
     */
    private String[] getSensorTypesForEquipment(Equipment equipment) {
        String name = equipment.getName() != null ? equipment.getName().toLowerCase() : "";
        String code = equipment.getEquipmentCode() != null ? equipment.getEquipmentCode().toLowerCase() : "";
        
        // 离心泵
        if (name.contains("泵") || code.contains("pump")) {
            return new String[]{"TEMPERATURE", "VIBRATION", "PRESSURE", "FLOW"};
        }
        // 空压机
        if (name.contains("压缩") || code.contains("comp")) {
            return new String[]{"TEMPERATURE", "PRESSURE", "VIBRATION"};
        }
        // 电机
        if (name.contains("电机") || code.contains("motor")) {
            return new String[]{"TEMPERATURE", "VIBRATION", "CURRENT", "SPEED"};
        }
        // 减速机
        if (name.contains("减速") || code.contains("gear")) {
            return new String[]{"TEMPERATURE", "VIBRATION", "SPEED"};
        }
        // 默认传感器
        return new String[]{"TEMPERATURE", "VIBRATION", "PRESSURE"};
    }

    /**
     * 生成传感器数据（根据设备状态自动判断是否异常）
     */
    private Map<String, Object> generateSensorData(Equipment equipment, String sensorType) {
        String status = equipment.getStatus() != null ? equipment.getStatus() : "RUNNING";
        boolean isAbnormal = "WARNING".equalsIgnoreCase(status) || "FAULT".equalsIgnoreCase(status);
        return generateSensorData(equipment, sensorType, isAbnormal);
    }

    /**
     * 生成传感器数据（指定是否异常）
     */
    private Map<String, Object> generateSensorData(Equipment equipment, String sensorType, boolean isAbnormal) {
        Map<String, Object> data = new LinkedHashMap<>();
        
        String equipmentCode = equipment.getEquipmentCode() != null ? 
            equipment.getEquipmentCode() : equipment.getId().toString();
        
        data.put("equipmentCode", equipmentCode);
        data.put("equipmentId", equipment.getId().toString());
        data.put("equipmentName", equipment.getName());
        data.put("sensorType", sensorType);
        data.put("timestamp", LocalDateTime.now().toString());
        data.put("isAbnormal", isAbnormal);
        
        // 根据传感器类型生成不同的值和单位
        switch (sensorType) {
            case "TEMPERATURE":
                if (isAbnormal) {
                    data.put("value", 70 + random.nextDouble() * 25); // 70-95°C (偏高)
                } else {
                    data.put("value", 35 + random.nextDouble() * 20); // 35-55°C (正常)
                }
                data.put("unit", "°C");
                data.put("thresholdMin", 10);
                data.put("thresholdMax", 80);
                data.put("sensorName", "温度传感器");
                break;
            case "PRESSURE":
                if (isAbnormal) {
                    data.put("value", 180 + random.nextDouble() * 30); // 偏高
                } else {
                    data.put("value", 100 + random.nextDouble() * 50); // 正常
                }
                data.put("unit", "bar");
                data.put("thresholdMin", 50);
                data.put("thresholdMax", 200);
                data.put("sensorName", "压力传感器");
                break;
            case "VIBRATION":
                if (isAbnormal) {
                    data.put("value", 7.5 + random.nextDouble() * 3.5); // 超标
                } else {
                    data.put("value", random.nextDouble() * 4); // 正常
                }
                data.put("unit", "mm/s");
                data.put("thresholdMin", 0);
                data.put("thresholdMax", 7.0);
                data.put("sensorName", "振动传感器");
                break;
            case "CURRENT":
                if (isAbnormal) {
                    data.put("value", 25 + random.nextDouble() * 10); // 偏高
                } else {
                    data.put("value", 12 + random.nextDouble() * 8); // 正常
                }
                data.put("unit", "A");
                data.put("thresholdMin", 0);
                data.put("thresholdMax", 30);
                data.put("sensorName", "电流传感器");
                break;
            case "SPEED":
                if (isAbnormal) {
                    data.put("value", 800 + random.nextDouble() * 300); // 异常
                } else {
                    data.put("value", 1400 + random.nextDouble() * 200); // 正常
                }
                data.put("unit", "RPM");
                data.put("thresholdMin", 0);
                data.put("thresholdMax", 3000);
                data.put("sensorName", "转速传感器");
                break;
            case "FLOW":
                if (isAbnormal) {
                    data.put("value", 80 + random.nextDouble() * 30); // 偏低
                } else {
                    data.put("value", 130 + random.nextDouble() * 30); // 正常
                }
                data.put("unit", "m³/h");
                data.put("thresholdMin", 100);
                data.put("thresholdMax", 200);
                data.put("sensorName", "流量传感器");
                break;
            default:
                data.put("value", random.nextDouble() * 100);
                data.put("unit", "");
                data.put("sensorName", "自定义传感器");
        }
        
        data.put("sensorCode", equipmentCode + "-" + sensorType + "-001");
        data.put("dataSource", "MOCK_API");
        
        return data;
    }

    /**
     * 生成默认传感器数据（当设备表为空时使用）
     */
    private Map<String, Object> generateDefaultSensorData(String equipmentCode, String sensorType) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("equipmentCode", equipmentCode);
        data.put("sensorType", sensorType);
        data.put("timestamp", LocalDateTime.now().toString());
        data.put("isAbnormal", false);
        data.put("value", 25 + random.nextDouble() * 20);
        data.put("unit", "°C");
        data.put("thresholdMin", 10);
        data.put("thresholdMax", 80);
        data.put("sensorName", "温度传感器");
        data.put("sensorCode", equipmentCode + "-" + sensorType + "-001");
        data.put("dataSource", "MOCK_API");
        return data;
    }
}