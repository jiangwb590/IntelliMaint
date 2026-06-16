package com.llmops.integration.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 传感器位置配置实体
 * 定义传感器在设备数字孪生视图中的坐标映射
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "sensor_position_config")
public class SensorPositionConfigEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    /** 关联设备ID */
    @Column(name = "equipment_id", nullable = false)
    private UUID equipmentId;

    /** 传感器编码（与SensorData.sensorCode对应） */
    @Column(name = "sensor_code", length = 100, nullable = false)
    private String sensorCode;

    /** 传感器名称 */
    @Column(name = "sensor_name", length = 200)
    private String sensorName;

    /** 传感器类型: TEMPERATURE / PRESSURE / VIBRATION / VOLTAGE / CURRENT / SPEED / FLOW / LEVEL / CUSTOM */
    @Column(name = "sensor_type", length = 50)
    private String sensorType;

    /** 在SVG视图中的X坐标（百分比0-100） */
    @Column(name = "position_x", nullable = false)
    private Double positionX;

    /** 在SVG视图中的Y坐标（百分比0-100） */
    @Column(name = "position_y", nullable = false)
    private Double positionY;

    /** 所属部件区域名称（如: 主轴、液压系统、电机） */
    @Column(name = "zone_name", length = 100)
    private String zoneName;

    /** 显示半径（像素），默认16 */
    @Column(name = "display_radius")
    private Integer displayRadius;

    /** 排序 */
    @Column(name = "sort_order")
    private Integer sortOrder;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (displayRadius == null) {
            displayRadius = 16;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
