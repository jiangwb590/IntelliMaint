package com.llmops.knowledge.controller;

import com.llmops.common.result.Result;
import com.llmops.common.web.context.AppRequestContextHolder;
import com.llmops.knowledge.dto.DegradationSummaryDTO;
import com.llmops.knowledge.dto.DegradationTrajectoryDTO;
import com.llmops.knowledge.dto.DegradationTrajectoryDTO.*;
import com.llmops.knowledge.entity.DegradationEvent;
import com.llmops.knowledge.entity.DegradationSnapshot;
import com.llmops.knowledge.entity.Equipment;
import com.llmops.knowledge.repository.DegradationEventRepository;
import com.llmops.knowledge.repository.DegradationSnapshotRepository;
import com.llmops.knowledge.repository.EquipmentRepository;
import com.llmops.knowledge.repository.SensorDataRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 退化轨迹分析接口
 */
@RestController
@RequestMapping("/degradation")
@RequiredArgsConstructor
@Tag(name = "退化轨迹分析", description = "设备退化轨迹、RUL预测、退化阶段判定")
public class DegradationController {

    private final DegradationSnapshotRepository snapshotRepository;
    private final DegradationEventRepository eventRepository;
    private final EquipmentRepository equipmentRepository;
    private final SensorDataRepository sensorDataRepository;

    /**
     * 获取完整退化轨迹
     */
    @GetMapping("/equipment/{equipmentId}/trajectory")
    @Operation(summary = "获取完整退化轨迹")
    public Result<DegradationTrajectoryDTO> getTrajectory(
            @PathVariable UUID equipmentId,
            @RequestParam(required = false, defaultValue = "30") Integer days
    ) {
        LocalDateTime end = LocalDateTime.now();
        LocalDateTime start = end.minusDays(days);

        // 获取设备信息
        Equipment equipment = equipmentRepository.findById(equipmentId).orElse(null);
        String equipmentCode = equipment != null ? equipment.getEquipmentCode() : "";
        String equipmentName = equipment != null ? equipment.getName() : "";

        // 获取快照序列
        List<DegradationSnapshot> snapshots = snapshotRepository
                .findByEquipmentIdAndSnapshotTimeBetweenOrderBySnapshotTimeAsc(equipmentId, start, end);

        // 转换快照为DTO
        List<SnapshotPoint> snapshotPoints = new ArrayList<>();
        String currentPhase = "NORMAL";
        BigDecimal currentRate = BigDecimal.ZERO;
        Integer rulHours = null;

        for (DegradationSnapshot s : snapshots) {
            snapshotPoints.add(SnapshotPoint.builder()
                    .time(s.getSnapshotTime().toString())
                    .healthScore(s.getHealthScore())
                    .faultProbability(s.getFaultProbability())
                    .anomalyScore(s.getAnomalyScore())
                    .degradationRate(s.getDegradationRate())
                    .phase(s.getDegradationPhase())
                    .build());
            currentPhase = s.getDegradationPhase();
            currentRate = s.getDegradationRate();
            rulHours = s.getRemainingUsefulLifeHours();
        }

        // 获取事件标注
        List<DegradationEvent> events = eventRepository
                .findByEquipmentIdAndEventTimeBetweenOrderByEventTimeAsc(equipmentId, start, end);

        List<EventAnnotation> eventAnnotations = new ArrayList<>();
        for (DegradationEvent e : events) {
            eventAnnotations.add(EventAnnotation.builder()
                    .time(e.getEventTime().toString())
                    .type(e.getEventType())
                    .title(e.getTitle())
                    .severity(e.getSeverity())
                    .healthScoreAtEvent(e.getHealthScoreAtEvent())
                    .build());
        }

        // 计算阶段转换
        List<PhaseTransition> transitions = calculatePhaseTransitions(snapshots);

        // 获取多参数趋势
        List<ParamTrend> multiParamTrends = getMultiParamTrends(equipmentId, start, end);

        // 获取最新快照的RUL
        DegradationSnapshot latest = snapshots.isEmpty() ? null : snapshots.get(snapshots.size() - 1);
        RULConfidenceInterval rulCI = null;
        if (latest != null && (latest.getRulConfidenceLower() != null || latest.getRulConfidenceUpper() != null)) {
            rulCI = RULConfidenceInterval.builder()
                    .lower(latest.getRulConfidenceLower())
                    .upper(latest.getRulConfidenceUpper())
                    .build();
        }

        String phaseLabel = getPhaseLabel(currentPhase);

        DegradationTrajectoryDTO dto = DegradationTrajectoryDTO.builder()
                .equipmentId(equipmentId.toString())
                .equipmentCode(equipmentCode)
                .equipmentName(equipmentName)
                .currentPhase(currentPhase)
                .currentPhaseLabel(phaseLabel)
                .degradationRate(currentRate)
                .remainingUsefulLifeHours(rulHours)
                .rulConfidenceInterval(rulCI)
                .snapshots(snapshotPoints)
                .events(eventAnnotations)
                .multiParamTrends(multiParamTrends)
                .phaseTransitions(transitions)
                .build();

        return Result.success(dto);
    }

    /**
     * 获取退化概要
     */
    @GetMapping("/equipment/{equipmentId}/summary")
    @Operation(summary = "获取退化概要")
    public Result<DegradationSummaryDTO> getSummary(@PathVariable UUID equipmentId) {
        Equipment equipment = equipmentRepository.findById(equipmentId).orElse(null);
        String equipmentCode = equipment != null ? equipment.getEquipmentCode() : "";
        String equipmentName = equipment != null ? equipment.getName() : "";

        DegradationSnapshot latest = snapshotRepository
                .findFirstByEquipmentIdOrderBySnapshotTimeDesc(equipmentId)
                .orElse(null);

        DegradationSummaryDTO summary;
        if (latest != null) {
            // 计算处于当前阶段天数
            int daysInPhase = 0;
            Optional<DegradationSnapshot> phaseStart = snapshotRepository
                    .findFirstByEquipmentIdAndDegradationPhaseOrderBySnapshotTimeDesc(
                            equipmentId, latest.getDegradationPhase());
            if (phaseStart.isPresent() && phaseStart.get().getSnapshotTime() != null) {
                daysInPhase = (int) java.time.Duration.between(
                        phaseStart.get().getSnapshotTime(), LocalDateTime.now()).toDays();
            }

            summary = DegradationSummaryDTO.builder()
                    .equipmentId(equipmentId.toString())
                    .equipmentName(equipmentName)
                    .equipmentCode(equipmentCode)
                    .currentPhase(latest.getDegradationPhase())
                    .currentPhaseLabel(getPhaseLabel(latest.getDegradationPhase()))
                    .currentHealthScore(latest.getHealthScore())
                    .degradationRate(latest.getDegradationRate())
                    .remainingUsefulLifeHours(latest.getRemainingUsefulLifeHours())
                    .rulConfidenceLower(latest.getRulConfidenceLower())
                    .rulConfidenceUpper(latest.getRulConfidenceUpper())
                    .daysInCurrentPhase(daysInPhase)
                    .dominantSensorType(latest.getDominantSensorType())
                    .dominantSensorTrend(latest.getDominantSensorTrend())
                    .build();
        } else {
            summary = DegradationSummaryDTO.builder()
                    .equipmentId(equipmentId.toString())
                    .equipmentName(equipmentName)
                    .equipmentCode(equipmentCode)
                    .currentPhase("NORMAL")
                    .currentPhaseLabel("正常")
                    .currentHealthScore(null)
                    .degradationRate(BigDecimal.ZERO)
                    .daysInCurrentPhase(0)
                    .build();
        }

        return Result.success(summary);
    }

    /**
     * 获取退化速率
     */
    @GetMapping("/equipment/{equipmentId}/rate")
    @Operation(summary = "获取退化速率")
    public Result<Map<String, Object>> getRate(
            @PathVariable UUID equipmentId,
            @RequestParam(required = false, defaultValue = "14") Integer days
    ) {
        LocalDateTime end = LocalDateTime.now();
        LocalDateTime start = end.minusDays(days);

        List<DegradationSnapshot> snapshots = snapshotRepository
                .findByEquipmentIdAndSnapshotTimeBetweenOrderBySnapshotTimeAsc(equipmentId, start, end);

        List<Map<String, Object>> rateData = new ArrayList<>();
        for (DegradationSnapshot s : snapshots) {
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("time", s.getSnapshotTime().toString());
            point.put("rate", s.getDegradationRate());
            point.put("healthScore", s.getHealthScore());
            rateData.add(point);
        }

        BigDecimal currentRate = snapshots.isEmpty() ? BigDecimal.ZERO
                : snapshots.get(snapshots.size() - 1).getDegradationRate();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("currentRate", currentRate);
        result.put("rateHistory", rateData);

        return Result.success(result);
    }

    /**
     * 获取RUL预测
     */
    @GetMapping("/equipment/{equipmentId}/rul")
    @Operation(summary = "获取RUL预测")
    public Result<Map<String, Object>> getRUL(@PathVariable UUID equipmentId) {
        DegradationSnapshot latest = snapshotRepository
                .findFirstByEquipmentIdOrderBySnapshotTimeDesc(equipmentId)
                .orElse(null);

        Map<String, Object> result = new LinkedHashMap<>();
        if (latest != null) {
            result.put("remainingUsefulLifeHours", latest.getRemainingUsefulLifeHours());
            result.put("confidenceLower", latest.getRulConfidenceLower());
            result.put("confidenceUpper", latest.getRulConfidenceUpper());
            result.put("healthScore", latest.getHealthScore());
            result.put("degradationRate", latest.getDegradationRate());
        } else {
            result.put("remainingUsefulLifeHours", null);
            result.put("confidenceLower", null);
            result.put("confidenceUpper", null);
        }

        return Result.success(result);
    }

    /**
     * 获取事件标注
     */
    @GetMapping("/equipment/{equipmentId}/events")
    @Operation(summary = "获取事件标注")
    public Result<List<Map<String, Object>>> getEvents(
            @PathVariable UUID equipmentId,
            @RequestParam(required = false, defaultValue = "30") Integer days
    ) {
        LocalDateTime end = LocalDateTime.now();
        LocalDateTime start = end.minusDays(days);

        List<DegradationEvent> events = eventRepository
                .findByEquipmentIdAndEventTimeBetweenOrderByEventTimeAsc(equipmentId, start, end);

        List<Map<String, Object>> result = new ArrayList<>();
        for (DegradationEvent e : events) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", e.getId().toString());
            map.put("eventType", e.getEventType());
            map.put("eventTime", e.getEventTime().toString());
            map.put("title", e.getTitle());
            map.put("description", e.getDescription());
            map.put("severity", e.getSeverity());
            map.put("healthScoreAtEvent", e.getHealthScoreAtEvent());
            result.add(map);
        }

        return Result.success(result);
    }

    /**
     * 获取多参数退化对比
     */
    @GetMapping("/equipment/{equipmentId}/multi-param")
    @Operation(summary = "获取多参数退化对比")
    public Result<List<ParamTrend>> getMultiParam(
            @PathVariable UUID equipmentId,
            @RequestParam(required = false) List<String> sensorTypes,
            @RequestParam(required = false, defaultValue = "7") Integer days
    ) {
        LocalDateTime end = LocalDateTime.now();
        LocalDateTime start = end.minusDays(days);

        List<ParamTrend> trends = getMultiParamTrends(equipmentId, start, end, sensorTypes);
        return Result.success(trends);
    }

    /**
     * 手动触发快照
     */
    @PostMapping("/equipment/{equipmentId}/snapshot")
    @Operation(summary = "手动触发退化快照")
    public Result<Map<String, Object>> captureSnapshot(@PathVariable UUID equipmentId) {
        // 注意：实际计算由 integration-service 的 DegradationAnalysisService 完成
        // 这里返回当前最新快照信息
        DegradationSnapshot latest = snapshotRepository
                .findFirstByEquipmentIdOrderBySnapshotTimeDesc(equipmentId)
                .orElse(null);

        Map<String, Object> result = new LinkedHashMap<>();
        if (latest != null) {
            result.put("id", latest.getId().toString());
            result.put("phase", latest.getDegradationPhase());
            result.put("phaseLabel", getPhaseLabel(latest.getDegradationPhase()));
            result.put("healthScore", latest.getHealthScore());
            result.put("degradationRate", latest.getDegradationRate());
            result.put("snapshotTime", latest.getSnapshotTime().toString());
        } else {
            result.put("message", "暂无快照数据，请等待定时任务或通过integration-service触发");
        }

        return Result.success(result);
    }

    /**
     * 工作空间退化概览
     */
    @GetMapping("/workspace/overview")
    @Operation(summary = "工作空间退化概览")
    public Result<Map<String, Object>> getWorkspaceOverview() {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();

        // 按阶段统计设备数
        List<Object[]> phaseCounts = snapshotRepository.countByPhase(workspaceId);

        Map<String, Long> phaseDistribution = new LinkedHashMap<>();
        phaseDistribution.put("NORMAL", 0L);
        phaseDistribution.put("MILD_DEGRADATION", 0L);
        phaseDistribution.put("MODERATE_DEGRADATION", 0L);
        phaseDistribution.put("SEVERE_DEGRADATION", 0L);
        phaseDistribution.put("FAULT", 0L);

        for (Object[] row : phaseCounts) {
            String phase = (String) row[0];
            Long count = (Long) row[1];
            phaseDistribution.put(phase, count);
        }

        // 获取最近的退化事件
        List<DegradationEvent> recentEvents = eventRepository
                .findByWorkspaceIdOrderByEventTimeDesc(workspaceId);

        List<Map<String, Object>> recentEventList = new ArrayList<>();
        int limit = Math.min(recentEvents.size(), 20);
        for (int i = 0; i < limit; i++) {
            DegradationEvent e = recentEvents.get(i);
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", e.getId().toString());
            map.put("equipmentId", e.getEquipmentId().toString());
            map.put("eventType", e.getEventType());
            map.put("eventTime", e.getEventTime().toString());
            map.put("title", e.getTitle());
            map.put("severity", e.getSeverity());
            recentEventList.add(map);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("phaseDistribution", phaseDistribution);
        result.put("totalEquipment", phaseDistribution.values().stream().mapToLong(Long::longValue).sum());
        result.put("recentEvents", recentEventList);

        return Result.success(result);
    }

    // ================== 辅助方法 ==================

    private List<PhaseTransition> calculatePhaseTransitions(List<DegradationSnapshot> snapshots) {
        List<PhaseTransition> transitions = new ArrayList<>();
        String prevPhase = null;

        for (DegradationSnapshot s : snapshots) {
            String currentPhase = s.getDegradationPhase();
            if (prevPhase != null && !prevPhase.equals(currentPhase)) {
                transitions.add(PhaseTransition.builder()
                        .fromPhase(prevPhase)
                        .toPhase(currentPhase)
                        .transitionTime(s.getSnapshotTime().toString())
                        .triggerEvent("健康分数变化")
                        .build());
            }
            prevPhase = currentPhase;
        }

        return transitions;
    }

    private List<ParamTrend> getMultiParamTrends(UUID equipmentId, LocalDateTime start, LocalDateTime end) {
        return getMultiParamTrends(equipmentId, start, end, null);
    }

    private List<ParamTrend> getMultiParamTrends(UUID equipmentId, LocalDateTime start, LocalDateTime end,
                                                   List<String> sensorTypes) {
        if (sensorTypes == null || sensorTypes.isEmpty()) {
            sensorTypes = List.of("VIBRATION", "TEMPERATURE");
        }

        List<ParamTrend> trends = new ArrayList<>();

        for (String type : sensorTypes) {
            var sensorDataList = sensorDataRepository
                    .findByEquipmentIdAndSensorTypeAndTimestampBetweenOrderByTimestampAsc(
                            equipmentId, type, start, end);

            if (sensorDataList.isEmpty()) continue;

            List<DataPoint> dataPoints = new ArrayList<>();
            String unit = "";
            for (var sd : sensorDataList) {
                dataPoints.add(DataPoint.builder()
                        .time(sd.getTimestamp().toString())
                        .value(sd.getValue() != null ? BigDecimal.valueOf(sd.getValue()) : null)
                        .isAbnormal(sd.getIsAbnormal())
                        .build());
                if (sd.getUnit() != null) unit = sd.getUnit();
            }

            String label = getSensorTypeLabel(type);
            trends.add(ParamTrend.builder()
                    .sensorType(type)
                    .label(label)
                    .unit(unit)
                    .dataPoints(dataPoints)
                    .build());
        }

        return trends;
    }

    private String getPhaseLabel(String phase) {
        return switch (phase) {
            case "NORMAL" -> "正常";
            case "MILD_DEGRADATION" -> "轻微退化";
            case "MODERATE_DEGRADATION" -> "中度退化";
            case "SEVERE_DEGRADATION" -> "严重退化";
            case "FAULT" -> "故障";
            default -> phase;
        };
    }

    private String getSensorTypeLabel(String type) {
        return switch (type) {
            case "TEMPERATURE" -> "温度";
            case "PRESSURE" -> "压力";
            case "VIBRATION" -> "振动";
            case "VOLTAGE" -> "电压";
            case "CURRENT" -> "电流";
            case "SPEED" -> "转速";
            case "FLOW" -> "流量";
            case "LEVEL" -> "液位";
            default -> type;
        };
    }
}
