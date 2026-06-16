package com.llmops.integration.service;

import com.llmops.integration.dto.FactoryMapDTO;
import com.llmops.integration.dto.FactoryMapDTO.*;
import com.llmops.integration.entity.EquipmentMapPositionEntity;
import com.llmops.integration.entity.FloorEntity;
import com.llmops.integration.entity.WorkshopEntity;
import com.llmops.integration.prediction.HealthAssessment;
import com.llmops.integration.prediction.HealthService;
import com.llmops.integration.repository.EquipmentMapPositionRepository;
import com.llmops.integration.repository.FloorRepository;
import com.llmops.integration.repository.WorkshopRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 工厂地图服务
 * 管理车间、楼层、设备位置的CRUD及地图视图数据聚合
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FactoryMapService {

    private final WorkshopRepository workshopRepo;
    private final FloorRepository floorRepo;
    private final EquipmentMapPositionRepository positionRepo;
    private final HealthService healthService;

    // ==================== 概览与视图 ====================

    /**
     * 获取工厂概览：所有车间+楼层+设备统计
     */
    public FactoryOverviewDTO getOverview(UUID workspaceId) {
        List<WorkshopEntity> workshops = workshopRepo.findByWorkspaceIdOrderBySortOrder(workspaceId);

        List<WorkshopOverviewDTO> workshopDTOs = workshops.stream().map(ws -> {
            List<FloorEntity> floors = floorRepo.findByWorkshopIdOrderByFloorNumber(ws.getId());
            List<FloorSummaryDTO> floorSummaries = floors.stream().map(f -> {
                List<EquipmentMapPositionEntity> positions = positionRepo.findByFloorId(f.getId());
                Map<String, Integer> healthStats = computeHealthStats(positions);
                return FloorSummaryDTO.builder()
                        .id(f.getId())
                        .name(f.getName())
                        .equipmentCount(positions.size())
                        .healthyCount(healthStats.get("healthy"))
                        .warningCount(healthStats.get("warning"))
                        .criticalCount(healthStats.get("critical"))
                        .build();
            }).toList();

            int totalEq = floorSummaries.stream().mapToInt(FloorSummaryDTO::getEquipmentCount).sum();

            return WorkshopOverviewDTO.builder()
                    .id(ws.getId())
                    .name(ws.getName())
                    .workshopCode(ws.getWorkshopCode())
                    .floorCount(floors.size())
                    .totalEquipment(totalEq)
                    .floors(floorSummaries)
                    .build();
        }).toList();

        // 工作空间汇总统计
        int totalAll = 0, healthyAll = 0, warningAll = 0, criticalAll = 0;
        for (WorkshopOverviewDTO ws : workshopDTOs) {
            totalAll += ws.getTotalEquipment();
            for (FloorSummaryDTO f : ws.getFloors()) {
                healthyAll += f.getHealthyCount();
                warningAll += f.getWarningCount();
                criticalAll += f.getCriticalCount();
            }
        }

        int offlineAll = totalAll - healthyAll - warningAll - criticalAll;
        if (offlineAll < 0) offlineAll = 0;

        return FactoryOverviewDTO.builder()
                .workshops(workshopDTOs)
                .workspaceStats(MapStatistics.builder()
                        .totalEquipment(totalAll)
                        .healthyCount(healthyAll)
                        .warningCount(warningAll)
                        .criticalCount(criticalAll)
                        .activeAlerts(0)
                        .offlineCount(offlineAll)
                        .build())
                .build();
    }

    /**
     * 获取楼层地图完整视图（核心API）
     */
    public FactoryMapViewDTO getFloorView(UUID floorId, UUID workspaceId) {
        FloorEntity floor = floorRepo.findById(floorId)
                .orElseThrow(() -> new IllegalArgumentException("楼层不存在: " + floorId));

        WorkshopEntity workshop = workshopRepo.findById(floor.getWorkshopId())
                .orElseThrow(() -> new IllegalArgumentException("车间不存在"));

        List<EquipmentMapPositionEntity> positions = positionRepo.findByFloorId(floorId);

        // 构建设备标记列表，聚合健康评分
        List<EquipmentMarkerDTO> markers = positions.stream().map(pos -> {
            EquipmentMarkerDTO.EquipmentMarkerDTOBuilder builder = EquipmentMarkerDTO.builder()
                    .positionId(pos.getId())
                    .equipmentId(pos.getEquipmentId())
                    .equipmentCode(pos.getEquipmentCode())
                    .equipmentName(pos.getEquipmentName())
                    .markerType(pos.getMarkerType())
                    .positionX(pos.getPositionX())
                    .positionY(pos.getPositionY())
                    .markerSize(pos.getMarkerSize())
                    .rotation(pos.getRotation())
                    .zoneLabel(pos.getZoneLabel());

            // 获取健康评分（缓存优先，未命中则按需评估）
            try {
                Optional<HealthAssessment> haOpt = healthService.getCachedAssessment(pos.getEquipmentId());
                if (!haOpt.isPresent()) {
                    haOpt = Optional.ofNullable(healthService.assessHealth(pos.getEquipmentId()));
                }
                if (haOpt.isPresent()) {
                    HealthAssessment ha = haOpt.get();
                    builder.healthScore(ha.getHealthScore())
                            .healthLevel(ha.getHealthLevel() != null ? ha.getHealthLevel().name() : null)
                            .status(determineStatus(ha.getHealthScore()));
                } else {
                    builder.healthScore(null).status("unknown");
                }
            } catch (Exception e) {
                log.warn("[FactoryMap] 获取设备{}健康评分失败: {}", pos.getEquipmentId(), e.getMessage());
                builder.healthScore(null).status("unknown");
            }

            builder.faultCount(0).hasActiveAlert(false);
            return builder.build();
        }).toList();

        // 统计
        Map<String, Integer> healthStats = computeHealthStats(positions);

        return FactoryMapViewDTO.builder()
                .workshopId(workshop.getId())
                .workshopName(workshop.getName())
                .floorId(floor.getId())
                .floorName(floor.getName())
                .floorPlanSvg(floor.getFloorPlanSvg())
                .floorPlanWidth(floor.getFloorPlanWidth())
                .floorPlanHeight(floor.getFloorPlanHeight())
                .equipmentMarkers(markers)
                .statistics(MapStatistics.builder()
                        .totalEquipment(markers.size())
                        .healthyCount(healthStats.get("healthy"))
                        .warningCount(healthStats.get("warning"))
                        .criticalCount(healthStats.get("critical"))
                        .activeAlerts(0)
                        .build())
                .build();
    }

    // ==================== 车间CRUD ====================

    public WorkshopDTO createWorkshop(UUID workspaceId, WorkshopCreateDTO dto) {
        WorkshopEntity entity = WorkshopEntity.builder()
                .workspaceId(workspaceId)
                .name(dto.getName())
                .workshopCode(dto.getWorkshopCode())
                .description(dto.getDescription())
                .floorPlanSvg(dto.getFloorPlanSvg())
                .floorPlanWidth(dto.getFloorPlanWidth())
                .floorPlanHeight(dto.getFloorPlanHeight())
                .sortOrder(dto.getSortOrder())
                .build();
        entity = workshopRepo.save(entity);

        // 如果有平面图，自动创建默认楼层
        if (dto.getFloorPlanSvg() != null && !dto.getFloorPlanSvg().isBlank()) {
            FloorEntity defaultFloor = FloorEntity.builder()
                    .workspaceId(workspaceId)
                    .workshopId(entity.getId())
                    .name("1F")
                    .floorNumber(1)
                    .floorPlanSvg(dto.getFloorPlanSvg())
                    .floorPlanWidth(dto.getFloorPlanWidth())
                    .floorPlanHeight(dto.getFloorPlanHeight())
                    .build();
            floorRepo.save(defaultFloor);
        }

        return toWorkshopDTO(entity);
    }

    public WorkshopDTO updateWorkshop(UUID workshopId, UUID workspaceId, WorkshopUpdateDTO dto) {
        WorkshopEntity entity = workshopRepo.findById(workshopId)
                .orElseThrow(() -> new IllegalArgumentException("车间不存在: " + workshopId));
        if (dto.getName() != null) entity.setName(dto.getName());
        if (dto.getWorkshopCode() != null) entity.setWorkshopCode(dto.getWorkshopCode());
        if (dto.getDescription() != null) entity.setDescription(dto.getDescription());
        if (dto.getSortOrder() != null) entity.setSortOrder(dto.getSortOrder());
        entity = workshopRepo.save(entity);
        return toWorkshopDTO(entity);
    }

    @Transactional
    public void deleteWorkshop(UUID workshopId) {
        // 级联删除：先删设备位置，再删楼层，再删车间
        List<FloorEntity> floors = floorRepo.findByWorkshopIdOrderByFloorNumber(workshopId);
        for (FloorEntity floor : floors) {
            positionRepo.deleteByFloorId(floor.getId());
        }
        floorRepo.deleteByWorkshopId(workshopId);
        workshopRepo.deleteById(workshopId);
    }

    public WorkshopDTO updateWorkshopFloorPlan(UUID workshopId, FloorPlanUploadDTO dto) {
        WorkshopEntity entity = workshopRepo.findById(workshopId)
                .orElseThrow(() -> new IllegalArgumentException("车间不存在: " + workshopId));
        entity.setFloorPlanSvg(sanitizeSvg(dto.getFloorPlanSvg()));
        if (dto.getWidth() != null) entity.setFloorPlanWidth(dto.getWidth());
        if (dto.getHeight() != null) entity.setFloorPlanHeight(dto.getHeight());
        entity = workshopRepo.save(entity);
        return toWorkshopDTO(entity);
    }

    public List<WorkshopDTO> getWorkshops(UUID workspaceId) {
        return workshopRepo.findByWorkspaceIdOrderBySortOrder(workspaceId).stream()
                .map(this::toWorkshopDTO)
                .toList();
    }

    public WorkshopDTO getWorkshopDetail(UUID workshopId) {
        WorkshopEntity entity = workshopRepo.findById(workshopId)
                .orElseThrow(() -> new IllegalArgumentException("车间不存在: " + workshopId));
        return toWorkshopDTO(entity);
    }

    // ==================== 楼层CRUD ====================

    public FloorDTO createFloor(UUID workshopId, UUID workspaceId, FloorCreateDTO dto) {
        FloorEntity entity = FloorEntity.builder()
                .workspaceId(workspaceId)
                .workshopId(workshopId)
                .name(dto.getName())
                .floorNumber(dto.getFloorNumber())
                .floorPlanSvg(dto.getFloorPlanSvg() != null ? sanitizeSvg(dto.getFloorPlanSvg()) : null)
                .floorPlanWidth(dto.getFloorPlanWidth())
                .floorPlanHeight(dto.getFloorPlanHeight())
                .sortOrder(dto.getSortOrder())
                .build();
        entity = floorRepo.save(entity);
        return toFloorDTO(entity);
    }

    public FloorDTO updateFloor(UUID floorId, FloorUpdateDTO dto) {
        FloorEntity entity = floorRepo.findById(floorId)
                .orElseThrow(() -> new IllegalArgumentException("楼层不存在: " + floorId));
        if (dto.getName() != null) entity.setName(dto.getName());
        if (dto.getFloorNumber() != null) entity.setFloorNumber(dto.getFloorNumber());
        if (dto.getSortOrder() != null) entity.setSortOrder(dto.getSortOrder());
        entity = floorRepo.save(entity);
        return toFloorDTO(entity);
    }

    @Transactional
    public void deleteFloor(UUID floorId) {
        positionRepo.deleteByFloorId(floorId);
        floorRepo.deleteById(floorId);
    }

    public FloorDTO updateFloorPlan(UUID floorId, FloorPlanUploadDTO dto) {
        FloorEntity entity = floorRepo.findById(floorId)
                .orElseThrow(() -> new IllegalArgumentException("楼层不存在: " + floorId));
        entity.setFloorPlanSvg(sanitizeSvg(dto.getFloorPlanSvg()));
        if (dto.getWidth() != null) entity.setFloorPlanWidth(dto.getWidth());
        if (dto.getHeight() != null) entity.setFloorPlanHeight(dto.getHeight());
        entity = floorRepo.save(entity);
        return toFloorDTO(entity);
    }

    public List<FloorDTO> getFloors(UUID workshopId) {
        return floorRepo.findByWorkshopIdOrderByFloorNumber(workshopId).stream()
                .map(this::toFloorDTO)
                .toList();
    }

    // ==================== 设备位置CRUD ====================

    public EquipmentMarkerDTO addPosition(UUID floorId, UUID workspaceId, PositionCreateDTO dto) {
        EquipmentMapPositionEntity entity = EquipmentMapPositionEntity.builder()
                .workspaceId(workspaceId)
                .floorId(floorId)
                .equipmentId(dto.getEquipmentId())
                .equipmentCode(dto.getEquipmentCode())
                .equipmentName(dto.getEquipmentName())
                .positionX(dto.getPositionX())
                .positionY(dto.getPositionY())
                .markerType(dto.getMarkerType() != null ? dto.getMarkerType() : "GENERIC")
                .markerSize(dto.getMarkerSize())
                .rotation(dto.getRotation())
                .zoneLabel(dto.getZoneLabel())
                .build();
        entity = positionRepo.save(entity);
        return toEquipmentMarkerDTO(entity);
    }

    public EquipmentMarkerDTO updatePosition(UUID positionId, PositionUpdateDTO dto) {
        EquipmentMapPositionEntity entity = positionRepo.findById(positionId)
                .orElseThrow(() -> new IllegalArgumentException("位置不存在: " + positionId));
        if (dto.getPositionX() != null) entity.setPositionX(dto.getPositionX());
        if (dto.getPositionY() != null) entity.setPositionY(dto.getPositionY());
        if (dto.getMarkerType() != null) entity.setMarkerType(dto.getMarkerType());
        if (dto.getMarkerSize() != null) entity.setMarkerSize(dto.getMarkerSize());
        if (dto.getRotation() != null) entity.setRotation(dto.getRotation());
        if (dto.getZoneLabel() != null) entity.setZoneLabel(dto.getZoneLabel());
        entity = positionRepo.save(entity);
        return toEquipmentMarkerDTO(entity);
    }

    public void removePosition(UUID positionId) {
        positionRepo.deleteById(positionId);
    }

    public List<EquipmentMarkerDTO> batchUpdatePositions(BatchPositionUpdateDTO dto) {
        List<EquipmentMarkerDTO> results = new ArrayList<>();
        for (PositionUpdateItem item : dto.getPositions()) {
            EquipmentMapPositionEntity entity = positionRepo.findById(item.getId())
                    .orElseThrow(() -> new IllegalArgumentException("位置不存在: " + item.getId()));
            if (item.getPositionX() != null) entity.setPositionX(item.getPositionX());
            if (item.getPositionY() != null) entity.setPositionY(item.getPositionY());
            entity = positionRepo.save(entity);
            results.add(toEquipmentMarkerDTO(entity));
        }
        return results;
    }

    public List<EquipmentMarkerDTO> getPositions(UUID floorId) {
        return positionRepo.findByFloorId(floorId).stream()
                .map(this::toEquipmentMarkerDTO)
                .toList();
    }

    /**
     * 自动布局：基于区域分组，在SVG平面图区域内均匀分布
     * 区域定位策略：从zoneLabel提取区域标识，映射到SVG平面中的逻辑区域
     */
    @Transactional
    public List<EquipmentMarkerDTO> autoLayout(UUID floorId, UUID workspaceId) {
        List<EquipmentMapPositionEntity> positions = positionRepo.findByFloorId(floorId);
        if (positions.isEmpty()) return List.of();

        FloorEntity floor = floorRepo.findById(floorId).orElseThrow();
        int svgW = floor.getFloorPlanWidth() != null ? floor.getFloorPlanWidth() : 1200;
        int svgH = floor.getFloorPlanHeight() != null ? floor.getFloorPlanHeight() : 800;

        // 按zoneLabel分组，保持顺序
        Map<String, List<EquipmentMapPositionEntity>> groups = positions.stream()
                .collect(Collectors.groupingBy(
                        p -> p.getZoneLabel() != null ? p.getZoneLabel() : "默认",
                        LinkedHashMap::new,
                        Collectors.toList()));

        // 计算区域网格布局：将平面图分为行x列的区域网格
        int numGroups = groups.size();
        int cols = (int) Math.ceil(Math.sqrt(numGroups));
        int rows = (int) Math.ceil((double) numGroups / cols);

        // 每个区域占用的SVG百分比范围
        double zoneW = 90.0 / cols;  // 留5%边距
        double zoneH = 80.0 / rows;  // 留10%上下边距

        int groupIdx = 0;
        for (Map.Entry<String, List<EquipmentMapPositionEntity>> entry : groups.entrySet()) {
            int zoneCol = groupIdx % cols;
            int zoneRow = groupIdx / cols;

            // 区域左上角基准坐标(百分比)
            double baseX = 5.0 + zoneCol * zoneW;
            double baseY = 10.0 + zoneRow * zoneH;

            List<EquipmentMapPositionEntity> items = entry.getValue();
            int itemCount = items.size();
            if (itemCount == 0) { groupIdx++; continue; }

            // 在区域内均匀分布设备
            int itemCols = (int) Math.ceil(Math.sqrt(itemCount));
            int itemRows = (int) Math.ceil((double) itemCount / itemCols);
            double cellW = zoneW / (itemCols + 1);
            double cellH = zoneH / (itemRows + 1);

            // 限制设备间距最小值，避免重叠
            double minSpacingX = 5.0;
            double minSpacingY = 8.0;
            cellW = Math.max(cellW, minSpacingX);
            cellH = Math.max(cellH, minSpacingY);

            for (int i = 0; i < items.size(); i++) {
                EquipmentMapPositionEntity pos = items.get(i);
                int itemCol = i % itemCols;
                int itemRow = i / itemCols;

                double x = baseX + cellW * (itemCol + 1);
                double y = baseY + cellH * (itemRow + 1);

                // 确保坐标在有效范围内
                x = Math.min(x, 95.0);
                y = Math.min(y, 90.0);

                pos.setPositionX(Math.round(x * 10.0) / 10.0);
                pos.setPositionY(Math.round(y * 10.0) / 10.0);
                positionRepo.save(pos);
            }
            groupIdx++;
        }

        return positionRepo.findByFloorId(floorId).stream()
                .map(this::toEquipmentMarkerDTO)
                .toList();
    }

    // ==================== 辅助方法 ====================

    private Map<String, Integer> computeHealthStats(List<EquipmentMapPositionEntity> positions) {
        int healthy = 0, warning = 0, critical = 0;
        for (EquipmentMapPositionEntity pos : positions) {
            try {
                // 先查缓存，未命中则按需评估（与 getFloorView 逻辑一致）
                Optional<HealthAssessment> haOpt = healthService.getCachedAssessment(pos.getEquipmentId());
                if (!haOpt.isPresent()) {
                    haOpt = Optional.ofNullable(healthService.assessHealth(pos.getEquipmentId()));
                }
                if (haOpt.isPresent()) {
                    int score = haOpt.get().getHealthScore();
                    if (score >= 80) healthy++;
                    else if (score >= 60) warning++;
                    else critical++;
                }
                // 无评估数据时不计入任何分类，避免将未知设备误判为"危险"
            } catch (Exception e) {
                log.warn("[FactoryMap] 设备{}健康评估失败，跳过统计: {}", pos.getEquipmentId(), e.getMessage());
            }
        }
        return Map.of("healthy", healthy, "warning", warning, "critical", critical);
    }

    private String determineStatus(Integer healthScore) {
        if (healthScore == null) return "unknown";
        if (healthScore >= 80) return "normal";
        if (healthScore >= 60) return "warning";
        return "fault";
    }

    private String sanitizeSvg(String svg) {
        if (svg == null) return null;
        // 移除潜在的脚本和事件属性，防止XSS
        return svg.replaceAll("<script[^>]*>.*?</script>", "")
                .replaceAll("on\\w+\\s*=", "data-removed=");
    }

    private WorkshopDTO toWorkshopDTO(WorkshopEntity entity) {
        return WorkshopDTO.builder()
                .id(entity.getId())
                .name(entity.getName())
                .workshopCode(entity.getWorkshopCode())
                .description(entity.getDescription())
                .floorCount((int) floorRepo.countByWorkshopId(entity.getId()))
                .totalEquipment(positionRepo.findByWorkspaceId(entity.getWorkspaceId()).size())
                .sortOrder(entity.getSortOrder())
                .build();
    }

    private FloorDTO toFloorDTO(FloorEntity entity) {
        return FloorDTO.builder()
                .id(entity.getId())
                .workshopId(entity.getWorkshopId())
                .name(entity.getName())
                .floorNumber(entity.getFloorNumber())
                .floorPlanWidth(entity.getFloorPlanWidth())
                .floorPlanHeight(entity.getFloorPlanHeight())
                .equipmentCount((int) positionRepo.countByFloorId(entity.getId()))
                .sortOrder(entity.getSortOrder())
                .build();
    }

    private EquipmentMarkerDTO toEquipmentMarkerDTO(EquipmentMapPositionEntity pos) {
        return EquipmentMarkerDTO.builder()
                .positionId(pos.getId())
                .equipmentId(pos.getEquipmentId())
                .equipmentCode(pos.getEquipmentCode())
                .equipmentName(pos.getEquipmentName())
                .markerType(pos.getMarkerType())
                .positionX(pos.getPositionX())
                .positionY(pos.getPositionY())
                .markerSize(pos.getMarkerSize())
                .rotation(pos.getRotation())
                .zoneLabel(pos.getZoneLabel())
                .build();
    }
}
