package com.llmops.integration.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 楼层实体
 * 定义车间下的楼层及其平面图配置
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "floor")
public class FloorEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    /** 所属车间ID */
    @Column(name = "workshop_id", nullable = false)
    private UUID workshopId;

    /** 楼层名称（如"1F"、"B1"） */
    @Column(name = "name", length = 100, nullable = false)
    private String name;

    /** 楼层数字（排序用） */
    @Column(name = "floor_number")
    private Integer floorNumber;

    /** 该楼层平面图SVG内容 */
    @Column(name = "floor_plan_svg", columnDefinition = "TEXT")
    private String floorPlanSvg;

    /** SVG viewBox宽度 */
    @Column(name = "floor_plan_width")
    private Integer floorPlanWidth;

    /** SVG viewBox高度 */
    @Column(name = "floor_plan_height")
    private Integer floorPlanHeight;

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
        if (floorPlanWidth == null) {
            floorPlanWidth = 1200;
        }
        if (floorPlanHeight == null) {
            floorPlanHeight = 800;
        }
        if (sortOrder == null) {
            sortOrder = 0;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
