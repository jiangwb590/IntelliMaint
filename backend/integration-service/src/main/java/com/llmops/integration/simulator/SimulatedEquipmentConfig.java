package com.llmops.integration.simulator;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * 模拟设备配置
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SimulatedEquipmentConfig {
    
    /**
     * 设备ID
     */
    private UUID id;
    
    /**
     * 设备编码
     */
    private String code;
    
    /**
     * 设备名称
     */
    private String name;
    
    /**
     * 设备类型: CNC, ROBOT, PRESS, CONVEYOR, PUMP, MOTOR
     */
    private String type;
    
    /**
     * 设备年龄（年）
     */
    private int ageYears;
    
    /**
     * 健康度基准 (0-100)
     */
    private int baseHealthScore;
    
    /**
     * 基础温度
     */
    private double baseTemperature;
    
    /**
     * 温度波动范围
     */
    private double temperatureVariance;
    
    /**
     * 基础振动
     */
    private double baseVibration;
    
    /**
     * 振动波动范围
     */
    private double vibrationVariance;
    
    /**
     * 额定转速
     */
    private double ratedRpm;
    
    /**
     * 额定功率
     */
    private double ratedPower;
    
    /**
     * 故障概率 (每小时)
     */
    private double faultProbability;
    
    /**
     * 是否处于故障状态
     */
    private boolean faulty;
    
    /**
     * 位置
     */
    private String location;
    
    /**
     * 部门
     */
    private String department;

    // ================== 预设设备配置 ==================
    
    /**
     * 创建数控机床配置
     */
    public static SimulatedEquipmentConfig cnc(String code, String name, String location) {
        return SimulatedEquipmentConfig.builder()
                .id(UUID.randomUUID())
                .code(code)
                .name(name)
                .type("CNC")
                .ageYears(3 + (int)(Math.random() * 8))
                .baseHealthScore(70 + (int)(Math.random() * 25))
                .baseTemperature(35 + Math.random() * 10)
                .temperatureVariance(5)
                .baseVibration(1.0 + Math.random() * 1.5)
                .vibrationVariance(0.5)
                .ratedRpm(3000)
                .ratedPower(15)
                .faultProbability(0.001)
                .location(location)
                .department("加工车间")
                .build();
    }
    
    /**
     * 创建工业机器人配置
     */
    public static SimulatedEquipmentConfig robot(String code, String name, String location) {
        return SimulatedEquipmentConfig.builder()
                .id(UUID.randomUUID())
                .code(code)
                .name(name)
                .type("ROBOT")
                .ageYears(2 + (int)(Math.random() * 6))
                .baseHealthScore(75 + (int)(Math.random() * 20))
                .baseTemperature(30 + Math.random() * 8)
                .temperatureVariance(4)
                .baseVibration(0.8 + Math.random() * 0.8)
                .vibrationVariance(0.3)
                .ratedRpm(0) // 机器人不用转速
                .ratedPower(5)
                .faultProbability(0.0005)
                .location(location)
                .department("焊接车间")
                .build();
    }
    
    /**
     * 创建液压冲床配置
     */
    public static SimulatedEquipmentConfig press(String code, String name, String location) {
        return SimulatedEquipmentConfig.builder()
                .id(UUID.randomUUID())
                .code(code)
                .name(name)
                .type("PRESS")
                .ageYears(5 + (int)(Math.random() * 10))
                .baseHealthScore(60 + (int)(Math.random() * 30))
                .baseTemperature(40 + Math.random() * 15)
                .temperatureVariance(8)
                .baseVibration(2.0 + Math.random() * 2.0)
                .vibrationVariance(1.0)
                .ratedRpm(60)
                .ratedPower(30)
                .faultProbability(0.002)
                .location(location)
                .department("冲压车间")
                .build();
    }
    
    /**
     * 创建泵类设备配置
     */
    public static SimulatedEquipmentConfig pump(String code, String name, String location) {
        return SimulatedEquipmentConfig.builder()
                .id(UUID.randomUUID())
                .code(code)
                .name(name)
                .type("PUMP")
                .ageYears(4 + (int)(Math.random() * 8))
                .baseHealthScore(65 + (int)(Math.random() * 25))
                .baseTemperature(25 + Math.random() * 10)
                .temperatureVariance(3)
                .baseVibration(1.5 + Math.random() * 1.0)
                .vibrationVariance(0.4)
                .ratedRpm(1500)
                .ratedPower(7.5)
                .faultProbability(0.0015)
                .location(location)
                .department("动力车间")
                .build();
    }
}
