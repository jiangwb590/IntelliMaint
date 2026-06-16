package com.llmops.integration.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 车间实体
 * 定义工厂车间及其平面图配置
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "workshop")
public class WorkshopEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    /** 车间名称 */
    @Column(name = "name", length = 200, nullable = false)
    private String name;

    /** 车间编码 */
    @Column(name = "workshop_code", length = 50)
    private String workshopCode;

    /** 描述 */
    @Column(name = "description", length = 500)
    private String description;

    /** 默认楼层平面图SVG内容（单层车间快捷方式） */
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
