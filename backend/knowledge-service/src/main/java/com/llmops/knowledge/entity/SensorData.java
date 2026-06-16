package com.llmops.knowledge.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 传感器数据实体
 * 用于存储设备实时传感器数据，支持设备健康状态计算
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "sensor_data", indexes = {
        @Index(name = "idx_sensor_equipment_time", columnList = "equipment_id, timestamp"),
        @Index(name = "idx_sensor_type", columnList = "sensor_type"),
        @Index(name = "idx_sensor_workspace", columnList = "workspace_id")
})
public class SensorData {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /**
     * 工作空间ID
     */
    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    /**
     * 设备ID
     */
    @Column(name = "equipment_id", nullable = false)
    private UUID equipmentId;

    /**
     * 设备编码（冗余字段，便于查询）
     */
    @Column(name = "equipment_code", length = 100)
    private String equipmentCode;

    /**
     * 传感器编码
     */
    @Column(name = "sensor_code", length = 100)
    private String sensorCode;

    /**
     * 传感器名称
     */
    @Column(name = "sensor_name", length = 200)
    private String sensorName;

    /**
     * 传感器类型
     * TEMPERATURE - 温度
     * PRESSURE - 压力
     * VIBRATION - 振动
     * VOLTAGE - 电压
     * CURRENT - 电流
     * SPEED - 转速
     * FLOW - 流量
     * LEVEL - 液位
     * CUSTOM - 自定义
     */
    @Column(name = "sensor_type", length = 50, nullable = false)
    private String sensorType;

    /**
     * 数值
     */
    @Column(name = "value", nullable = false)
    private Double value;

    /**
     * 单位
     */
    @Column(name = "unit", length = 20)
    private String unit;

    /**
     * 数据采集时间
     */
    @Column(name = "timestamp", nullable = false)
    private LocalDateTime timestamp;

    /**
     * 数据来源
     * IOT_GATEWAY - IoT网关
     * SCADA - SCADA系统
     * PLC - PLC直接采集
     * MANUAL - 手动录入
     * API - 第三方API
     */
    @Column(name = "data_source", length = 50)
    private String dataSource;

    /**
     * 预警阈值下限
     */
    @Column(name = "threshold_min")
    private Double thresholdMin;

    /**
     * 预警阈值上限
     */
    @Column(name = "threshold_max")
    private Double thresholdMax;

    /**
     * 是否异常
     */
    @Column(name = "is_abnormal")
    private Boolean isAbnormal;

    /**
     * 原始数据（JSON格式，存储额外信息）
     */
    @Column(name = "raw_data", columnDefinition = "TEXT")
    private String rawData;

    /**
     * 创建时间
     */
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (timestamp == null) {
            timestamp = LocalDateTime.now();
        }
    }
}
