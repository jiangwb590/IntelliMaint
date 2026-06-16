package com.llmops.integration.prediction;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * 设备指标数据
 * 用于健康度评估的输入数据
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EquipmentMetrics {

    /**
     * 设备ID
     */
    private UUID equipmentId;

    /**
     * 设备编码
     */
    private String equipmentCode;

    /**
     * 设备名称
     */
    private String equipmentName;

    /**
     * 设备类型
     */
    private String equipmentType;

    // ================== 可靠性指标 ==================

    /**
     * 30天内故障次数
     */
    @Builder.Default
    private int faultCount30Days = 0;

    /**
     * 平均故障间隔时间（小时）
     */
    @Builder.Default
    private double mtbf = 720.0;

    /**
     * 平均修复时间（小时）
     */
    @Builder.Default
    private double mttr = 2.0;

    /**
     * 设备可用率 (0-1)
     */
    @Builder.Default
    private double availability = 0.98;

    // ================== 性能指标 ==================

    /**
     * 性能指标 (0-1)
     */
    @Builder.Default
    private double performanceIndex = 0.9;

    /**
     * 当前负载率 (0-1)
     */
    @Builder.Default
    private double loadRate = 0.7;

    /**
     * 能效比
     */
    @Builder.Default
    private double energyEfficiency = 0.85;

    // ================== 维护指标 ==================

    /**
     * 维护任务完成率 (0-1)
     */
    @Builder.Default
    private double maintenanceCompletionRate = 0.95;

    /**
     * 计划维护执行率 (0-1)
     */
    @Builder.Default
    private double plannedMaintenanceRate = 0.9;

    /**
     * 备件可用率 (0-1)
     */
    @Builder.Default
    private double sparePartsAvailability = 0.9;

    // ================== 设备年龄 ==================

    /**
     * 设备年龄（年）
     */
    @Builder.Default
    private int ageYears = 3;

    /**
     * 预期寿命（年）
     */
    @Builder.Default
    private int expectedLifespanYears = 15;

    /**
     * 剩余寿命比例 (0-1)
     */
    @Builder.Default
    private double remainingLifeRatio = 0.8;

    // ================== 运行环境 ==================

    /**
     * 环境温度（摄氏度）
     */
    @Builder.Default
    private double environmentTemp = 25.0;

    /**
     * 环境湿度（%）
     */
    @Builder.Default
    private double environmentHumidity = 50.0;

    /**
     * 振动等级（mm/s）
     */
    @Builder.Default
    private double vibrationLevel = 1.5;

    /**
     * 噪音等级（dB）
     */
    @Builder.Default
    private double noiseLevel = 70.0;

    // ================== 实时数据 ==================

    /**
     * 最后一次故障时间
     */
    private LocalDateTime lastFaultTime;

    /**
     * 最后一次维护时间
     */
    private LocalDateTime lastMaintenanceTime;

    /**
     * 下次计划维护时间
     */
    private LocalDateTime nextMaintenanceTime;

    /**
     * 数据采集时间
     */
    private LocalDateTime collectedAt;

    /**
     * 数据质量评分 (0-1)
     */
    @Builder.Default
    private double dataQuality = 0.9;

    /**
     * 扩展指标
     */
    private Map<String, Object> extendedMetrics;

    /**
     * 创建默认指标（用于测试）
     */
    public static EquipmentMetrics createDefault(UUID equipmentId, String equipmentCode, String equipmentName) {
        return EquipmentMetrics.builder()
                .equipmentId(equipmentId)
                .equipmentCode(equipmentCode)
                .equipmentName(equipmentName)
                .collectedAt(LocalDateTime.now())
                .build();
    }

    /**
     * 创建模拟数据（用于测试）
     */
    public static EquipmentMetrics createSimulated(UUID equipmentId, String equipmentCode, String equipmentName) {
        return EquipmentMetrics.builder()
                .equipmentId(equipmentId)
                .equipmentCode(equipmentCode)
                .equipmentName(equipmentName)
                .faultCount30Days((int) (Math.random() * 5))
                .mtbf(200 + Math.random() * 800)
                .mttr(1 + Math.random() * 10)
                .availability(0.85 + Math.random() * 0.15)
                .performanceIndex(0.7 + Math.random() * 0.3)
                .loadRate(0.5 + Math.random() * 0.5)
                .maintenanceCompletionRate(0.8 + Math.random() * 0.2)
                .ageYears((int) (Math.random() * 12))
                .environmentTemp(20 + Math.random() * 20)
                .vibrationLevel(0.5 + Math.random() * 5)
                .dataQuality(0.8 + Math.random() * 0.2)
                .collectedAt(LocalDateTime.now())
                .build();
    }
}
