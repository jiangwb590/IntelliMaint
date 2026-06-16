package com.llmops.integration.controller;

import com.llmops.common.result.Result;
import com.llmops.integration.simulator.DataSimulator;
import com.llmops.integration.simulator.SimulatedDataPoint;
import com.llmops.integration.simulator.SimulatedEquipmentConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 模拟数据 API
 * 
 * 提供模拟的 MES/ERP/SCADA 数据接口，用于测试和演示
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/simulator")
@RequiredArgsConstructor
@Tag(name = "Simulator API", description = "模拟数据接口")
public class SimulatorController {

    private final DataSimulator dataSimulator;

    // ================== 设备管理 ==================

    /**
     * 获取所有模拟设备
     */
    @GetMapping("/equipments")
    @Operation(summary = "获取所有模拟设备", description = "获取所有模拟设备配置列表")
    public Result<List<SimulatedEquipmentConfig>> getAllEquipments() {
        List<SimulatedEquipmentConfig> configs = dataSimulator.getAllEquipmentConfigs();
        return Result.success(configs);
    }

    /**
     * 获取单个设备配置
     */
    @GetMapping("/equipments/{id}")
    @Operation(summary = "获取设备配置", description = "获取指定设备的配置信息")
    public Result<SimulatedEquipmentConfig> getEquipment(@PathVariable UUID id) {
        SimulatedEquipmentConfig config = dataSimulator.getEquipmentConfig(id);
        if (config == null) {
            return Result.error(404, "设备不存在");
        }
        return Result.success(config);
    }

    // ================== 实时数据 ==================

    /**
     * 生成所有设备数据
     */
    @PostMapping("/data/generate")
    @Operation(summary = "生成数据", description = "生成所有设备的模拟数据")
    public Result<List<SimulatedDataPoint>> generateData() {
        List<SimulatedDataPoint> dataPoints = dataSimulator.generateAllDataPoints();
        return Result.success(dataPoints);
    }

    /**
     * 生成单个设备数据
     */
    @PostMapping("/data/generate/{equipmentId}")
    @Operation(summary = "生成单个设备数据", description = "生成指定设备的模拟数据")
    public Result<SimulatedDataPoint> generateDataForEquipment(@PathVariable UUID equipmentId) {
        SimulatedDataPoint dataPoint = dataSimulator.generateDataPoint(equipmentId);
        if (dataPoint == null) {
            return Result.error(404, "设备不存在");
        }
        return Result.success(dataPoint);
    }

    /**
     * 获取最新数据
     */
    @GetMapping("/data/latest")
    @Operation(summary = "获取最新数据", description = "获取所有设备的最新数据")
    public Result<List<SimulatedDataPoint>> getLatestData() {
        List<SimulatedDataPoint> dataPoints = dataSimulator.getAllLatestDataPoints();
        return Result.success(dataPoints);
    }

    /**
     * 获取单个设备最新数据
     */
    @GetMapping("/data/latest/{equipmentId}")
    @Operation(summary = "获取单个设备最新数据", description = "获取指定设备的最新数据")
    public Result<SimulatedDataPoint> getLatestDataForEquipment(@PathVariable UUID equipmentId) {
        SimulatedDataPoint dataPoint = dataSimulator.getLatestDataPoint(equipmentId);
        if (dataPoint == null) {
            return Result.error(404, "设备不存在或无数据");
        }
        return Result.success(dataPoint);
    }

    // ================== 故障模拟 ==================

    /**
     * 设置设备故障状态
     */
    @PostMapping("/fault/{equipmentId}")
    @Operation(summary = "设置故障状态", description = "模拟设备故障")
    public Result<Void> setFaultState(
            @PathVariable UUID equipmentId,
            @RequestParam(defaultValue = "true") boolean faulty) {
        dataSimulator.setFaultState(equipmentId, faulty);
        return Result.success(null);
    }

    /**
     * 获取告警统计
     */
    @GetMapping("/alarms/stats")
    @Operation(summary = "告警统计", description = "获取各设备的告警次数统计")
    public Result<Map<UUID, Integer>> getAlarmStats() {
        return Result.success(dataSimulator.getAlarmCounts());
    }

    // ================== 定时数据生成 ==================

    /**
     * 定时生成数据（每10秒）
     */
    @Scheduled(fixedRate = 10000)
    public void scheduledDataGeneration() {
        try {
            List<SimulatedDataPoint> dataPoints = dataSimulator.generateAllDataPoints();
            long criticalCount = dataPoints.stream()
                    .filter(d -> "CRITICAL".equals(d.getHealthStatus()))
                    .count();
            
            if (criticalCount > 0) {
                log.warn("[SimulatorController] Generated data with {} critical alerts", criticalCount);
            }
        } catch (Exception e) {
            log.error("[SimulatorController] Scheduled data generation failed: {}", e.getMessage());
        }
    }
}
