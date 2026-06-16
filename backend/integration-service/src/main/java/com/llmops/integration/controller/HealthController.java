package com.llmops.integration.controller;

import com.llmops.common.result.Result;
import com.llmops.integration.prediction.EquipmentMetrics;
import com.llmops.integration.prediction.HealthAssessment;
import com.llmops.integration.prediction.HealthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * 设备健康度 API
 */
@Slf4j
@RestController
@RequestMapping("/health")
@RequiredArgsConstructor
@Tag(name = "Health Assessment API", description = "设备健康度评估接口")
public class HealthController {

    private final HealthService healthService;

    /**
     * 评估设备健康度
     */
    @PostMapping("/assess/{equipmentId}")
    @Operation(summary = "评估设备健康度", description = "对指定设备进行健康度评估")
    public Result<HealthAssessment> assessHealth(
            @PathVariable UUID equipmentId) {
        HealthAssessment assessment = healthService.assessHealth(equipmentId);
        return Result.success(assessment);
    }

    /**
     * 获取缓存的评估结果
     */
    @GetMapping("/assessment/{equipmentId}")
    @Operation(summary = "获取评估结果", description = "获取设备的健康度评估结果（缓存）")
    public Result<HealthAssessment> getAssessment(
            @PathVariable UUID equipmentId) {
        return healthService.getCachedAssessment(equipmentId)
                .map(Result::success)
                .orElse(Result.error(404, "未找到评估结果，请先执行评估"));
    }

    /**
     * 批量评估
     */
    @PostMapping("/assess/batch")
    @Operation(summary = "批量评估", description = "批量评估多个设备的健康度")
    public Result<List<HealthAssessment>> batchAssess(
            @RequestBody List<UUID> equipmentIds) {
        List<HealthAssessment> results = healthService.batchAssess(equipmentIds);
        return Result.success(results);
    }

    /**
     * 获取评估历史
     */
    @GetMapping("/history/{equipmentId}")
    @Operation(summary = "评估历史", description = "获取设备的健康度评估历史")
    public Result<List<HealthAssessment>> getHistory(
            @PathVariable UUID equipmentId,
            @RequestParam(defaultValue = "10") int limit) {
        List<HealthAssessment> history = healthService.getAssessmentHistory(equipmentId, limit);
        return Result.success(history);
    }

    /**
     * 模拟评估（用于测试）
     */
    @PostMapping("/simulate/{equipmentId}")
    @Operation(summary = "模拟评估", description = "使用模拟数据进行健康度评估（测试用）")
    public Result<HealthAssessment> simulateAssessment(
            @PathVariable UUID equipmentId,
            @RequestParam(defaultValue = "") String equipmentCode,
            @RequestParam(defaultValue = "测试设备") String equipmentName) {
        
        // 创建模拟数据
        EquipmentMetrics metrics = EquipmentMetrics.createSimulated(
                equipmentId, equipmentCode, equipmentName);
        
        // 执行评估
        HealthAssessment assessment = healthService.assessHealth(equipmentId);
        
        return Result.success(assessment);
    }

    /**
     * 获取健康度趋势
     */
    @GetMapping("/trend/{equipmentId}")
    @Operation(summary = "健康度趋势", description = "获取设备的健康度变化趋势")
    public Result<HealthTrend> getTrend(
            @PathVariable UUID equipmentId,
            @RequestParam(defaultValue = "7") int days) {
        
        List<HealthAssessment> history = healthService.getAssessmentHistory(equipmentId, days);
        
        HealthTrend trend = HealthTrend.builder()
                .equipmentId(equipmentId)
                .days(days)
                .dataPoints(history.stream()
                        .map(a -> HealthTrend.DataPoint.builder()
                                .time(a.getAssessedAt())
                                .score(a.getHealthScore())
                                .level(a.getHealthLevel().name())
                                .build())
                        .toList())
                .averageScore(history.stream()
                        .mapToInt(HealthAssessment::getHealthScore)
                        .average()
                        .orElse(0))
                .trend(calculateTrend(history))
                .build();
        
        return Result.success(trend);
    }

    private String calculateTrend(List<HealthAssessment> history) {
        if (history.size() < 2) {
            return "INSUFFICIENT_DATA";
        }
        
        int recentAvg = history.stream()
                .limit(3)
                .mapToInt(HealthAssessment::getHealthScore)
                .sum() / Math.min(3, history.size());
        
        int olderAvg = history.stream()
                .skip(3)
                .limit(3)
                .mapToInt(HealthAssessment::getHealthScore)
                .sum() / Math.max(1, Math.min(3, history.size() - 3));
        
        int diff = recentAvg - olderAvg;
        if (diff > 5) {
            return "IMPROVING";
        } else if (diff < -5) {
            return "DECLINING";
        } else {
            return "STABLE";
        }
    }

    /**
     * 健康度趋势
     */
    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class HealthTrend {
        private UUID equipmentId;
        private int days;
        private List<DataPoint> dataPoints;
        private double averageScore;
        private String trend;

        @lombok.Data
        @lombok.Builder
        @lombok.NoArgsConstructor
        @lombok.AllArgsConstructor
        public static class DataPoint {
            private java.time.LocalDateTime time;
            private int score;
            private String level;
        }
    }
}
