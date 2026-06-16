package com.llmops.integration.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 设备地图位置实体
 * 定义设备在车间楼层平面图上的坐标映射
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "equipment_map_position")
public class EquipmentMapPositionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    /** 所属楼层ID */
    @Column(name = "floor_id", nullable = false)
    private UUID floorId;

    /** 关联设备ID（knowledge-service） */
    @Column(name = "equipment_id", nullable = false)
    private UUID equipmentId;

    /** 设备编码（冗余，减少Feign调用） */
    @Column(name = "equipment_code", length = 100)
    private String equipmentCode;

    /** 设备名称（冗余） */
    @Column(name = "equipment_name", length = 200)
    private String equipmentName;

    /** SVG X坐标百分比（0-100），与SensorPositionConfigEntity一致 */
    @Column(name = "position_x", nullable = false)
    private Double positionX;

    /** SVG Y坐标百分比（0-100） */
    @Column(name = "position_y", nullable = false)
    private Double positionY;

    /** 标记大小像素，默认24 */
    @Column(name = "marker_size")
    private Integer markerSize;

    /** 标记类型: MACHINE / PUMP / CNC / ROBOT / CONVEYOR / GENERIC */
    @Column(name = "marker_type", length = 30)
    private String markerType;

    /** 旋转角度（0-360，默认0） */
    @Column(name = "rotation")
    private Double rotation;

    /** 区域标签（如"A区-数控区"） */
    @Column(name = "zone_label", length = 100)
    private String zoneLabel;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (markerSize == null) {
            markerSize = 24;
        }
        if (rotation == null) {
            rotation = 0.0;
        }
        if (markerType == null) {
            markerType = "GENERIC";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
