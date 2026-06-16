package com.llmops.integration.service;

import com.llmops.integration.dto.InspectionDTO;
import com.llmops.integration.entity.*;
import com.llmops.integration.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 巡检管理服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InspectionService {

    private final InspectionRouteRepository routeRepository;
    private final InspectionCheckpointRepository checkpointRepository;
    private final InspectionRecordRepository recordRepository;
    private final InspectionCheckpointResultRepository resultRepository;

    // ==================== 路线管理 ====================

    @Transactional
    public InspectionDTO.RouteDetail createRoute(UUID workspaceId, InspectionDTO.CreateRouteRequest request) {
        InspectionRouteEntity route = InspectionRouteEntity.builder()
                .workspaceId(workspaceId)
                .name(request.getName())
                .routeCode(request.getRouteCode())
                .description(request.getDescription())
                .frequency(request.getFrequency())
                .customCron(request.getCustomCron())
                .estimatedDurationMinutes(request.getEstimatedDurationMinutes())
                .status("DRAFT")
                .build();
        route = routeRepository.save(route);

        List<InspectionCheckpointEntity> checkpoints = new ArrayList<>();
        if (request.getCheckpoints() != null) {
            for (InspectionDTO.CreateCheckpointRequest cpReq : request.getCheckpoints()) {
                InspectionCheckpointEntity cp = buildCheckpointEntity(workspaceId, route.getId(), cpReq);
                checkpoints.add(checkpointRepository.save(cp));
            }
        }

        return toRouteDetail(route, checkpoints);
    }

    public List<InspectionDTO.RouteSummary> getRoutes(UUID workspaceId, String status) {
        List<InspectionRouteEntity> routes = status != null
                ? routeRepository.findByWorkspaceIdAndStatusOrderByCreatedAtDesc(workspaceId, status)
                : routeRepository.findByWorkspaceIdOrderByCreatedAtDesc(workspaceId);

        return routes.stream().map(r -> {
            int cpCount = checkpointRepository.findByRouteIdOrderBySequenceAsc(r.getId()).size();
            return toRouteSummary(r, cpCount);
        }).collect(Collectors.toList());
    }

    public InspectionDTO.RouteDetail getRouteDetail(UUID routeId) {
        InspectionRouteEntity route = routeRepository.findById(routeId)
                .orElseThrow(() -> new RuntimeException("巡检路线不存在: " + routeId));
        List<InspectionCheckpointEntity> checkpoints = checkpointRepository.findByRouteIdOrderBySequenceAsc(routeId);
        return toRouteDetail(route, checkpoints);
    }

    @Transactional
    public InspectionDTO.RouteDetail updateRoute(UUID routeId, InspectionDTO.CreateRouteRequest request) {
        InspectionRouteEntity route = routeRepository.findById(routeId)
                .orElseThrow(() -> new RuntimeException("巡检路线不存在: " + routeId));

        if (!"DRAFT".equals(route.getStatus())) {
            throw new IllegalStateException("只有DRAFT状态的路线可以编辑");
        }

        route.setName(request.getName());
        route.setDescription(request.getDescription());
        route.setFrequency(request.getFrequency());
        route.setCustomCron(request.getCustomCron());
        route.setEstimatedDurationMinutes(request.getEstimatedDurationMinutes());
        route = routeRepository.save(route);

        // 重建检查点
        checkpointRepository.deleteByRouteId(routeId);
        List<InspectionCheckpointEntity> checkpoints = new ArrayList<>();
        if (request.getCheckpoints() != null) {
            for (InspectionDTO.CreateCheckpointRequest cpReq : request.getCheckpoints()) {
                InspectionCheckpointEntity cp = buildCheckpointEntity(route.getWorkspaceId(), routeId, cpReq);
                checkpoints.add(checkpointRepository.save(cp));
            }
        }

        return toRouteDetail(route, checkpoints);
    }

    @Transactional
    public InspectionDTO.RouteSummary publishRoute(UUID routeId) {
        InspectionRouteEntity route = routeRepository.findById(routeId)
                .orElseThrow(() -> new RuntimeException("巡检路线不存在: " + routeId));

        if (!"DRAFT".equals(route.getStatus())) {
            throw new IllegalStateException("只有DRAFT状态可以发布");
        }

        List<InspectionCheckpointEntity> checkpoints = checkpointRepository.findByRouteIdOrderBySequenceAsc(routeId);
        if (checkpoints.isEmpty()) {
            throw new IllegalStateException("路线至少需要一个检查点");
        }

        route.setStatus("PUBLISHED");
        route = routeRepository.save(route);
        return toRouteSummary(route, checkpoints.size());
    }

    // ==================== 巡检执行 ====================

    @Transactional
    public InspectionDTO.RecordDetail startInspection(UUID workspaceId, String inspectorName, InspectionDTO.StartInspectionRequest request) {
        InspectionRouteEntity route = routeRepository.findById(request.getRouteId())
                .orElseThrow(() -> new RuntimeException("巡检路线不存在"));

        if (!"PUBLISHED".equals(route.getStatus())) {
            throw new IllegalStateException("只有PUBLISHED状态的路线可以执行巡检");
        }

        List<InspectionCheckpointEntity> checkpoints = checkpointRepository.findByRouteIdOrderBySequenceAsc(route.getId());

        // 创建巡检记录
        Map<String, Object> snapshot = new HashMap<>();
        snapshot.put("routeName", route.getName());
        snapshot.put("checkpointCount", checkpoints.size());

        InspectionRecordEntity record = InspectionRecordEntity.builder()
                .workspaceId(workspaceId)
                .routeId(route.getId())
                .routeName(route.getName())
                .inspectorName(inspectorName)
                .status("IN_PROGRESS")
                .startedAt(LocalDateTime.now())
                .totalCheckpoints(checkpoints.size())
                .routeSnapshot(snapshot)
                .build();
        record = recordRepository.save(record);

        // 创建各检查点的初始结果
        for (InspectionCheckpointEntity cp : checkpoints) {
            InspectionCheckpointResultEntity result = InspectionCheckpointResultEntity.builder()
                    .workspaceId(workspaceId)
                    .recordId(record.getId())
                    .checkpointId(cp.getId())
                    .sequence(cp.getSequence())
                    .equipmentId(cp.getEquipmentId())
                    .status("PENDING")
                    .build();
            resultRepository.save(result);
        }

        return toRecordDetail(record, resultRepository.findByRecordIdOrderBySequenceAsc(record.getId()));
    }

    @Transactional
    public InspectionDTO.CheckpointResultItem checkCheckpoint(UUID recordId, InspectionDTO.CheckCheckpointRequest request) {
        InspectionRecordEntity record = recordRepository.findById(recordId)
                .orElseThrow(() -> new RuntimeException("巡检记录不存在"));

        if (!"IN_PROGRESS".equals(record.getStatus())) {
            throw new IllegalStateException("只有进行中的巡检可以打卡");
        }

        InspectionCheckpointResultEntity result = resultRepository
                .findByRecordIdOrderBySequenceAsc(recordId).stream()
                .filter(r -> r.getCheckpointId().equals(request.getCheckpointId()))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("检查点结果不存在"));

        // GPS校验
        boolean geofencePassed = checkGeofence(request.getLatitude(), request.getLongitude(), request.getCheckpointId());

        // 判断是否正常
        boolean allNormal = true;
        if (request.getCheckResults() != null) {
            for (Map<String, Object> item : request.getCheckResults()) {
                Boolean isNormal = (Boolean) item.get("isNormal");
                if (isNormal != null && !isNormal) {
                    allNormal = false;
                    break;
                }
            }
        }

        result.setStatus(allNormal ? "CHECKED" : "ABNORMAL");
        result.setCheckResults(convertCheckResults(request.getCheckResults()));
        result.setPhotos(request.getPhotos());
        result.setRemark(request.getRemark());
        result.setLatitude(request.getLatitude());
        result.setLongitude(request.getLongitude());
        result.setGeofencePassed(geofencePassed);
        result.setCheckedAt(LocalDateTime.now());
        result = resultRepository.save(result);

        // 更新记录统计
        updateRecordStats(record);

        return toCheckpointResultItem(result);
    }

    @Transactional
    public InspectionDTO.CheckpointResultItem reportAbnormal(UUID recordId, InspectionDTO.ReportAbnormalRequest request) {
        InspectionRecordEntity record = recordRepository.findById(recordId)
                .orElseThrow(() -> new RuntimeException("巡检记录不存在"));

        if (!"IN_PROGRESS".equals(record.getStatus())) {
            throw new IllegalStateException("只有进行中的巡检可以上报异常");
        }

        InspectionCheckpointResultEntity result = resultRepository
                .findByRecordIdOrderBySequenceAsc(recordId).stream()
                .filter(r -> r.getCheckpointId().equals(request.getCheckpointId()))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("检查点结果不存在"));

        result.setStatus("ABNORMAL");
        result.setCheckResults(convertCheckResults(request.getCheckResults()));
        result.setPhotos(request.getPhotos());
        result.setLatitude(request.getLatitude());
        result.setLongitude(request.getLongitude());
        result.setCheckedAt(LocalDateTime.now());
        // faultCaseId 由外部调用方设置（通过 FaultCaseDispatchService）
        result = resultRepository.save(result);

        // 更新记录统计
        updateRecordStats(record);

        return toCheckpointResultItem(result);
    }

    @Transactional
    public InspectionDTO.RecordDetail completeInspection(UUID recordId) {
        InspectionRecordEntity record = recordRepository.findById(recordId)
                .orElseThrow(() -> new RuntimeException("巡检记录不存在"));

        if (!"IN_PROGRESS".equals(record.getStatus())) {
            throw new IllegalStateException("只有进行中的巡检可以完成");
        }

        record.setStatus("COMPLETED");
        record.setCompletedAt(LocalDateTime.now());
        record = recordRepository.save(record);

        return toRecordDetail(record, resultRepository.findByRecordIdOrderBySequenceAsc(recordId));
    }

    // ==================== 查询 ====================

    public List<InspectionDTO.RecordSummary> getMyInspections(String inspectorName, String status) {
        List<InspectionRecordEntity> records = recordRepository.findByInspectorIdAndStatusOrderByCreatedAtDesc(null, status);
        // 如果没有通过inspectorId查询，按inspectorName过滤
        if (inspectorName != null) {
            records = recordRepository.findByWorkspaceIdOrderByCreatedAtDesc(null).stream()
                    .filter(r -> inspectorName.equals(r.getInspectorName()))
                    .filter(r -> status == null || status.equals(r.getStatus()))
                    .collect(Collectors.toList());
        }
        return records.stream().map(this::toRecordSummary).collect(Collectors.toList());
    }

    public List<InspectionDTO.RecordSummary> getInspectionRecords(UUID workspaceId) {
        return recordRepository.findByWorkspaceIdOrderByCreatedAtDesc(workspaceId).stream()
                .map(this::toRecordSummary)
                .collect(Collectors.toList());
    }

    public InspectionDTO.RecordDetail getInspectionDetail(UUID recordId) {
        InspectionRecordEntity record = recordRepository.findById(recordId)
                .orElseThrow(() -> new RuntimeException("巡检记录不存在"));
        return toRecordDetail(record, resultRepository.findByRecordIdOrderBySequenceAsc(recordId));
    }

    // ==================== 私有方法 ====================

    private InspectionCheckpointEntity buildCheckpointEntity(UUID workspaceId, UUID routeId, InspectionDTO.CreateCheckpointRequest cpReq) {
        List<InspectionCheckpointEntity.CheckItem> checkItems = new ArrayList<>();
        if (cpReq.getCheckItems() != null) {
            for (Map<String, Object> item : cpReq.getCheckItems()) {
                checkItems.add(InspectionCheckpointEntity.CheckItem.builder()
                        .name((String) item.get("name"))
                        .type((String) item.get("type"))
                        .required((Boolean) item.get("required"))
                        .normalRange((Map<String, Object>) item.get("normalRange"))
                        .build());
            }
        }

        return InspectionCheckpointEntity.builder()
                .workspaceId(workspaceId)
                .routeId(routeId)
                .sequence(cpReq.getSequence())
                .equipmentId(cpReq.getEquipmentId())
                .equipmentCode(cpReq.getEquipmentCode())
                .equipmentName(cpReq.getEquipmentName())
                .location(cpReq.getLocation())
                .checkItems(checkItems)
                .requiresPhoto(cpReq.getRequiresPhoto())
                .latitude(cpReq.getLatitude())
                .longitude(cpReq.getLongitude())
                .geofenceRadius(cpReq.getGeofenceRadius())
                .build();
    }

    private boolean checkGeofence(BigDecimal lat, BigDecimal lng, UUID checkpointId) {
        if (lat == null || lng == null) return true; // 没有GPS则跳过校验

        return checkpointRepository.findById(checkpointId).map(cp -> {
            if (cp.getLatitude() == null || cp.getLongitude() == null) return true;

            double distance = calculateDistance(
                    lat.doubleValue(), lng.doubleValue(),
                    cp.getLatitude().doubleValue(), cp.getLongitude().doubleValue());
            int radius = cp.getGeofenceRadius() != null ? cp.getGeofenceRadius() : 50;
            return distance <= radius;
        }).orElse(true);
    }

    private double calculateDistance(double lat1, double lng1, double lat2, double lng2) {
        double earthRadius = 6371000; // meters
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return earthRadius * c;
    }

    private void updateRecordStats(InspectionRecordEntity record) {
        List<InspectionCheckpointResultEntity> results = resultRepository.findByRecordIdOrderBySequenceAsc(record.getId());
        long completed = results.stream().filter(r -> "CHECKED".equals(r.getStatus()) || "ABNORMAL".equals(r.getStatus())).count();
        long abnormal = results.stream().filter(r -> "ABNORMAL".equals(r.getStatus())).count();
        record.setCompletedCheckpoints((int) completed);
        record.setAbnormalCount((int) abnormal);
        recordRepository.save(record);
    }

    private List<InspectionCheckpointResultEntity.CheckResultItem> convertCheckResults(List<Map<String, Object>> items) {
        if (items == null) return null;
        return items.stream().map(item -> InspectionCheckpointResultEntity.CheckResultItem.builder()
                .itemName((String) item.get("itemName"))
                .value(item.get("value"))
                .isNormal((Boolean) item.get("isNormal"))
                .build()
        ).collect(Collectors.toList());
    }

    // ==================== DTO转换 ====================

    private InspectionDTO.RouteSummary toRouteSummary(InspectionRouteEntity r, int checkpointCount) {
        return InspectionDTO.RouteSummary.builder()
                .id(r.getId())
                .name(r.getName())
                .routeCode(r.getRouteCode())
                .description(r.getDescription())
                .frequency(r.getFrequency())
                .status(r.getStatus())
                .estimatedDurationMinutes(r.getEstimatedDurationMinutes())
                .checkpointCount(checkpointCount)
                .createdBy(r.getCreatedBy())
                .createdAt(formatTime(r.getCreatedAt()))
                .build();
    }

    private InspectionDTO.RouteDetail toRouteDetail(InspectionRouteEntity r, List<InspectionCheckpointEntity> checkpoints) {
        return InspectionDTO.RouteDetail.builder()
                .id(r.getId())
                .name(r.getName())
                .routeCode(r.getRouteCode())
                .description(r.getDescription())
                .frequency(r.getFrequency())
                .customCron(r.getCustomCron())
                .status(r.getStatus())
                .estimatedDurationMinutes(r.getEstimatedDurationMinutes())
                .createdBy(r.getCreatedBy())
                .createdAt(formatTime(r.getCreatedAt()))
                .checkpoints(checkpoints.stream().map(this::toCheckpointItem).collect(Collectors.toList()))
                .build();
    }

    private InspectionDTO.CheckpointItem toCheckpointItem(InspectionCheckpointEntity cp) {
        return InspectionDTO.CheckpointItem.builder()
                .id(cp.getId())
                .sequence(cp.getSequence())
                .equipmentId(cp.getEquipmentId())
                .equipmentCode(cp.getEquipmentCode())
                .equipmentName(cp.getEquipmentName())
                .location(cp.getLocation())
                .checkItems(cp.getCheckItems())
                .requiresPhoto(cp.getRequiresPhoto())
                .latitude(cp.getLatitude())
                .longitude(cp.getLongitude())
                .geofenceRadius(cp.getGeofenceRadius())
                .build();
    }

    private InspectionDTO.RecordSummary toRecordSummary(InspectionRecordEntity r) {
        return InspectionDTO.RecordSummary.builder()
                .id(r.getId())
                .routeId(r.getRouteId())
                .routeName(r.getRouteName())
                .inspectorName(r.getInspectorName())
                .status(r.getStatus())
                .startedAt(formatTime(r.getStartedAt()))
                .completedAt(formatTime(r.getCompletedAt()))
                .totalCheckpoints(r.getTotalCheckpoints())
                .completedCheckpoints(r.getCompletedCheckpoints())
                .abnormalCount(r.getAbnormalCount())
                .build();
    }

    private InspectionDTO.RecordDetail toRecordDetail(InspectionRecordEntity r, List<InspectionCheckpointResultEntity> results) {
        return InspectionDTO.RecordDetail.builder()
                .id(r.getId())
                .routeId(r.getRouteId())
                .routeName(r.getRouteName())
                .inspectorName(r.getInspectorName())
                .status(r.getStatus())
                .startedAt(formatTime(r.getStartedAt()))
                .completedAt(formatTime(r.getCompletedAt()))
                .totalCheckpoints(r.getTotalCheckpoints())
                .completedCheckpoints(r.getCompletedCheckpoints())
                .abnormalCount(r.getAbnormalCount())
                .results(results.stream().map(this::toCheckpointResultItem).collect(Collectors.toList()))
                .build();
    }

    private InspectionDTO.CheckpointResultItem toCheckpointResultItem(InspectionCheckpointResultEntity r) {
        return InspectionDTO.CheckpointResultItem.builder()
                .id(r.getId())
                .checkpointId(r.getCheckpointId())
                .sequence(r.getSequence())
                .equipmentName(null)
                .status(r.getStatus())
                .checkResults(r.getCheckResults() != null
                        ? r.getCheckResults().stream().map(cr -> {
                            Map<String, Object> map = new HashMap<>();
                            map.put("itemName", cr.getItemName());
                            map.put("value", cr.getValue());
                            map.put("isNormal", cr.getIsNormal());
                            return map;
                        }).collect(Collectors.toList())
                        : null)
                .photos(r.getPhotos())
                .remark(r.getRemark())
                .geofencePassed(r.getGeofencePassed())
                .faultCaseId(r.getFaultCaseId())
                .build();
    }

    private String formatTime(LocalDateTime time) {
        return time != null ? time.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) : null;
    }
}
