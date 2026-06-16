package com.llmops.knowledge.controller;

import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.Result;
import com.llmops.common.result.ResultCode;
import com.llmops.common.web.context.AppRequestContextHolder;
import com.llmops.knowledge.dto.SensorAggregateDTO;
import com.llmops.knowledge.dto.SensorAggregateDTO.AggregateInterval;
import com.llmops.knowledge.dto.SensorDataDTO;
import com.llmops.knowledge.entity.SensorData;
import com.llmops.knowledge.service.SensorDataService;
import com.llmops.knowledge.service.SensorTimeSeriesService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 传感器数据接口
 * 用于接收和处理设备传感器实时数据
 */
@RestController
@RequestMapping("/sensor-data")
@RequiredArgsConstructor
@Tag(name = "传感器数据", description = "设备传感器数据接收与查询接口")
public class SensorDataController {

    private final SensorDataService sensorDataService;
    private final SensorTimeSeriesService timeSeriesService;

    /**
     * 接收单条传感器数据
     */
    @PostMapping
    @Operation(summary = "接收传感器数据", description = "接收单条传感器数据，自动检测异常并存储")
    public Result<SensorData> receiveData(@Valid @RequestBody SensorDataDTO dto) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        SensorData data = sensorDataService.receiveSensorData(workspaceId, dto);
        return Result.success(data);
    }

    /**
     * 批量接收传感器数据
     */
    @PostMapping("/batch")
    @Operation(summary = "批量接收传感器数据", description = "一次接收设备多个传感器的数据")
    public Result<List<SensorData>> batchReceiveData(@Valid @RequestBody SensorDataDTO.BatchSensorDataDTO batchDTO) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        if (batchDTO.getSensors() == null || batchDTO.getSensors().isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_MISSING, "传感器数据列表不能为空");
        }
        List<SensorData> results = sensorDataService.batchReceiveSensorData(workspaceId, batchDTO);
        return Result.success(results);
    }

    /**
     * 获取设备最新传感器数据
     */
    @GetMapping("/equipment/{equipmentId}/latest")
    @Operation(summary = "获取设备最新传感器数据")
    public Result<List<SensorData>> getLatestData(@PathVariable UUID equipmentId) {
        List<SensorData> data = sensorDataService.getLatestSensorData(equipmentId);
        return Result.success(data);
    }

    /**
     * 获取设备传感器历史数据
     */
    @GetMapping("/equipment/{equipmentId}/history")
    @Operation(summary = "获取传感器历史数据")
    public Result<List<SensorData>> getHistoryData(
            @PathVariable UUID equipmentId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end
    ) {
        if (start == null) start = LocalDateTime.now().minusHours(24);
        if (end == null) end = LocalDateTime.now();
        List<SensorData> data = sensorDataService.getSensorDataHistory(equipmentId, start, end);
        return Result.success(data);
    }

    /**
     * 获取传感器趋势数据
     */
    @GetMapping("/equipment/{equipmentId}/trends")
    @Operation(summary = "获取传感器趋势数据", description = "查询传感器数据趋势，支持自动聚合")
    public Result<List<SensorAggregateDTO.SensorTrend>> getTrends(
            @PathVariable UUID equipmentId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end,
            @RequestParam(required = false, defaultValue = "1hour") String interval,
            @RequestParam(required = false) List<String> sensorTypes
    ) {
        if (start == null) start = LocalDateTime.now().minusHours(24);
        if (end == null) end = LocalDateTime.now();
        AggregateInterval aggregateInterval = AggregateInterval.fromCode(interval);
        List<SensorAggregateDTO.SensorTrend> trends = timeSeriesService.getSensorTrends(
                equipmentId, start, end, aggregateInterval, sensorTypes);
        return Result.success(trends);
    }

    /**
     * 获取传感器统计概览
     */
    @GetMapping("/equipment/{equipmentId}/statistics")
    @Operation(summary = "获取传感器统计概览")
    public Result<Map<String, Object>> getStatistics(
            @PathVariable UUID equipmentId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end
    ) {
        if (start == null) start = LocalDateTime.now().minusHours(24);
        if (end == null) end = LocalDateTime.now();
        Map<String, Object> stats = timeSeriesService.getSensorStatistics(equipmentId, start, end);
        return Result.success(stats);
    }

    /**
     * 获取异常数据列表
     */
    @GetMapping("/abnormal")
    @Operation(summary = "获取异常数据")
    public Result<List<Map<String, Object>>> getAbnormalData(
            @RequestParam(required = false, defaultValue = "24") Integer hours
    ) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        List<Map<String, Object>> data = timeSeriesService.getAbnormalOverview(workspaceId, hours);
        return Result.success(data);
    }

    /**
     * 获取设备健康趋势
     */
    @GetMapping("/equipment/{equipmentId}/health-trend")
    @Operation(summary = "获取设备健康趋势")
    public Result<List<Map<String, Object>>> getHealthTrend(
            @PathVariable UUID equipmentId,
            @RequestParam(required = false, defaultValue = "30") Integer days
    ) {
        List<Map<String, Object>> trend = timeSeriesService.getHealthTrend(equipmentId, days);
        return Result.success(trend);
    }

    /**
     * 计算设备健康指数
     */
    @GetMapping("/equipment/{equipmentId}/health-score")
    @Operation(summary = "计算设备健康指数")
    public Result<SensorDataService.EquipmentHealthScore> getHealthScore(@PathVariable UUID equipmentId) {
        SensorDataService.EquipmentHealthScore score = sensorDataService.calculateHealthScore(equipmentId);
        return Result.success(score);
    }
}
