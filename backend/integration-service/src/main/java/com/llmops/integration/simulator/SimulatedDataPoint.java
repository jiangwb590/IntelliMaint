package com.llmops.integration.simulator;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * 模拟设备数据点
 */
@Data
@Builder
public class SimulatedDataPoint {
    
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
    
    /**
     * 时间戳
     */
    private LocalDateTime timestamp;
    
    /**
     * 温度 (°C)
     */
    private Double temperature;
    
    /**
     * 振动 (mm/s)
     */
    private Double vibration;
    
    /**
     * 转速 (RPM)
     */
    private Double rpm;
    
    /**
     * 功率 (kW)
     */
    private Double power;
    
    /**
     * 压力 (MPa)
     */
    private Double pressure;
    
    /**
     * 电流 (A)
     */
    private Double current;
    
    /**
     * 负载率 (0-1)
     */
    private Double loadRate;
    
    /**
     * 效率 (0-1)
     */
    private Double efficiency;
    
    /**
     * 健康状态: NORMAL, WARNING, CRITICAL
     */
    private String healthStatus;
    
    /**
     * 扩展指标
     */
    private Map<String, Object> extendedMetrics;
}
