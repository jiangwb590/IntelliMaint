package com.llmops.common.feign;

import com.llmops.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 设备与传感器 Feign 客户端
 * 用于 integration-service 调用 knowledge-service 的设备管理接口
 */
@FeignClient(name = "knowledge-service", contextId = "equipmentSensorClient")
public interface EquipmentSensorClient {

    /**
     * 获取设备列表
     */
    @GetMapping("/equipment")
    Result<List<Map<String, Object>>> listEquipment(
            @RequestHeader("X-Workspace-Id") String workspaceId);

    /**
     * 获取设备健康评分
     */
    @GetMapping("/equipment/{id}/health-score")
    Result<EquipmentHealthScore> getEquipmentHealthScore(
            @PathVariable("id") UUID equipmentId);

    /**
     * 获取设备最新传感器数据
     */
    @GetMapping("/sensor-data/equipment/{equipmentId}/latest")
    Result<List<SensorReading>> getLatestSensorData(
            @PathVariable("equipmentId") UUID equipmentId);

    /**
     * 获取设备详情
     */
    @GetMapping("/equipment/{id}")
    Result<Map<String, Object>> getEquipment(
            @PathVariable("id") UUID equipmentId);

    /**
     * 设备健康评分记录
     */
    record EquipmentHealthScore(
            Double score,
            String status,
            Integer abnormalCount,
            Integer sensorCount
    ) {}

    /**
     * 传感器实时读数
     */
    record SensorReading(
            String sensorCode,
            String sensorName,
            String sensorType,
            Double value,
            String unit,
            Double thresholdMin,
            Double thresholdMax,
            Boolean isAbnormal
    ) {}
}
