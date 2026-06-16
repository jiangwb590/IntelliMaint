package com.llmops.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

/**
 * 工厂地图相关DTO
 */
public class FactoryMapDTO {

    // ==================== 查询响应 ====================

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WorkshopDTO {
        private UUID id;
        private String name;
        private String workshopCode;
        private String description;
        private int floorCount;
        private int totalEquipment;
        private Integer sortOrder;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FloorDTO {
        private UUID id;
        private UUID workshopId;
        private String name;
        private Integer floorNumber;
        private Integer floorPlanWidth;
        private Integer floorPlanHeight;
        private int equipmentCount;
        private Integer sortOrder;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EquipmentMarkerDTO {
        private UUID positionId;
        private UUID equipmentId;
        private String equipmentCode;
        private String equipmentName;
        private String markerType;
        private Double positionX;
        private Double positionY;
        private Integer markerSize;
        private Double rotation;
        private String zoneLabel;
        /** 健康评分 0-100，来自HealthService */
        private Integer healthScore;
        /** 健康等级: EXCELLENT/GOOD/FAIR/POOR/CRITICAL */
        private String healthLevel;
        /** 设备状态: normal/warning/fault */
        private String status;
        /** 故障次数 */
        private Integer faultCount;
        /** 是否有活跃告警 */
        private Boolean hasActiveAlert;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MapStatistics {
        private int totalEquipment;
        private int healthyCount;
        private int warningCount;
        private int criticalCount;
        private int activeAlerts;
        /** 离线设备数（= totalEquipment - healthyCount - warningCount - criticalCount） */
        private int offlineCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FactoryMapViewDTO {
        private UUID workshopId;
        private String workshopName;
        private UUID floorId;
        private String floorName;
        private String floorPlanSvg;
        private Integer floorPlanWidth;
        private Integer floorPlanHeight;
        private List<EquipmentMarkerDTO> equipmentMarkers;
        private MapStatistics statistics;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FloorSummaryDTO {
        private UUID id;
        private String name;
        private int equipmentCount;
        private int healthyCount;
        private int warningCount;
        private int criticalCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WorkshopOverviewDTO {
        private UUID id;
        private String name;
        private String workshopCode;
        private int floorCount;
        private int totalEquipment;
        private List<FloorSummaryDTO> floors;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FactoryOverviewDTO {
        private List<WorkshopOverviewDTO> workshops;
        private MapStatistics workspaceStats;
    }

    // ==================== 创建/更新请求 ====================

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WorkshopCreateDTO {
        private String name;
        private String workshopCode;
        private String description;
        private String floorPlanSvg;
        private Integer floorPlanWidth;
        private Integer floorPlanHeight;
        private Integer sortOrder;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WorkshopUpdateDTO {
        private String name;
        private String workshopCode;
        private String description;
        private Integer sortOrder;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FloorCreateDTO {
        private String name;
        private Integer floorNumber;
        private String floorPlanSvg;
        private Integer floorPlanWidth;
        private Integer floorPlanHeight;
        private Integer sortOrder;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FloorUpdateDTO {
        private String name;
        private Integer floorNumber;
        private Integer sortOrder;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FloorPlanUploadDTO {
        private String floorPlanSvg;
        private Integer width;
        private Integer height;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PositionCreateDTO {
        private UUID equipmentId;
        private Double positionX;
        private Double positionY;
        private String markerType;
        private Integer markerSize;
        private Double rotation;
        private String zoneLabel;
        /** 设备编码（冗余存储） */
        private String equipmentCode;
        /** 设备名称（冗余存储） */
        private String equipmentName;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PositionUpdateDTO {
        private Double positionX;
        private Double positionY;
        private String markerType;
        private Integer markerSize;
        private Double rotation;
        private String zoneLabel;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BatchPositionUpdateDTO {
        private List<PositionUpdateItem> positions;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PositionUpdateItem {
        private UUID id;
        private Double positionX;
        private Double positionY;
    }
}
