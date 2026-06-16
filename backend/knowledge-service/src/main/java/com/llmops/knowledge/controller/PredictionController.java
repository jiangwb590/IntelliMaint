package com.llmops.knowledge.controller;

import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.Result;
import com.llmops.common.result.ResultCode;
import com.llmops.common.web.context.AppRequestContextHolder;
import com.llmops.knowledge.dto.PredictionResultDTO;
import com.llmops.knowledge.entity.Equipment;
import com.llmops.knowledge.entity.PredictionResult;
import com.llmops.knowledge.repository.EquipmentRepository;
import com.llmops.knowledge.repository.PredictionResultRepository;
import com.llmops.knowledge.service.PredictionService;
import com.llmops.knowledge.service.ModelTrainingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 预测性维护接口
 */
@RestController
@RequestMapping("/prediction")
@RequiredArgsConstructor
@Tag(name = "预测性维护", description = "设备故障预测与预警接口")
public class PredictionController {

    private final PredictionService predictionService;
    private final PredictionResultRepository predictionResultRepository;
    private final EquipmentRepository equipmentRepository;
    private final ModelTrainingService modelTrainingService;

    /**
     * 对单个设备执行预测
     */
    @PostMapping("/equipment/{equipmentId}")
    @Operation(summary = "执行设备预测", description = "对指定设备执行故障概率预测")
    public Result<PredictionResultDTO> predict(@PathVariable UUID equipmentId) {
        try {
            PredictionResultDTO result = predictionService.predictFaultProbability(equipmentId);
            if (result == null) {
                throw new BusinessException(ResultCode.ERROR, "无法执行预测，请检查设备数据");
            }
            return Result.success(result);
        } catch (Exception e) {
            throw new BusinessException(ResultCode.ERROR, "预测失败: " + e.getMessage());
        }
    }

    /**
     * 批量预测
     */
    @PostMapping("/batch")
    @Operation(summary = "批量预测", description = "对多个设备执行预测")
    public Result<List<PredictionResultDTO>> predictBatch(@RequestBody List<UUID> equipmentIds) {
        try {
            List<PredictionResultDTO> results = predictionService.predictBatch(equipmentIds);
            return Result.success(results);
        } catch (Exception e) {
            throw new BusinessException(ResultCode.ERROR, "批量预测失败: " + e.getMessage());
        }
    }

    /**
     * 获取设备最新预测结果
     */
    @GetMapping("/equipment/{equipmentId}/latest")
    @Operation(summary = "获取最新预测", description = "获取设备最新的预测结果")
    public Result<PredictionResultDTO> getLatest(@PathVariable UUID equipmentId) {
        PredictionResultDTO result = predictionService.getLatestPrediction(equipmentId);
        if (result == null) {
            return Result.success(null);
        }
        return Result.success(result);
    }

    /**
     * 获取预测历史
     */
    @GetMapping("/equipment/{equipmentId}/history")
    @Operation(summary = "获取预测历史", description = "获取设备预测历史记录")
    public Result<List<PredictionResultDTO>> getHistory(
            @PathVariable UUID equipmentId,
            @RequestParam(required = false, defaultValue = "7") Integer days) {
        LocalDateTime since = LocalDateTime.now().minusDays(days);
        List<PredictionResult> results = predictionResultRepository
                .findByEquipmentIdAndCreatedAtAfterOrderByCreatedAtDesc(equipmentId, since);
        
        List<PredictionResultDTO> dtos = results.stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
        
        return Result.success(dtos);
    }

    /**
     * 获取工作空间高风险设备
     */
    @GetMapping("/high-risk")
    @Operation(summary = "获取高风险设备", description = "获取工作空间下高风险设备列表")
    public Result<List<PredictionResultDTO>> getHighRiskEquipment(
            @RequestParam(required = false, defaultValue = "24") Integer hours) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();

        LocalDateTime since = LocalDateTime.now().minusHours(hours);
        List<PredictionResult> results = predictionResultRepository.findHighRiskEquipment(workspaceId, since);
        
        List<PredictionResultDTO> dtos = results.stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
        
        return Result.success(dtos);
    }

    /**
     * 获取模型就绪状态（冷启动状态）
     */
    @GetMapping("/model-readiness")
    @Operation(summary = "模型就绪状态", description = "获取ML模型就绪状态，用于冷启动场景展示")
    public Result<Map<String, Object>> getModelReadiness() {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(modelTrainingService.getModelReadinessStatus(workspaceId));
    }

    /**
     * 获取风险分布统计
     */
    @GetMapping("/statistics")
    @Operation(summary = "风险分布统计", description = "获取各风险级别的设备数量统计")
    public Result<Map<String, Object>> getStatistics(
            @RequestParam(required = false, defaultValue = "24") Integer hours) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();

        LocalDateTime since = LocalDateTime.now().minusHours(hours);
        List<Object[]> counts = predictionResultRepository.countByRiskLevel(workspaceId, since);
        
        Map<String, Long> riskDistribution = new LinkedHashMap<>();
        riskDistribution.put("low", 0L);
        riskDistribution.put("medium", 0L);
        riskDistribution.put("high", 0L);
        riskDistribution.put("critical", 0L);
        
        for (Object[] row : counts) {
            String level = (String) row[0];
            Long count = (Long) row[1];
            riskDistribution.put(level, count);
        }

        return Result.success(Map.of(
                "riskDistribution", riskDistribution,
                "totalPredictions", riskDistribution.values().stream().mapToLong(Long::longValue).sum()
        ));
    }

    /**
     * 获取预测准确率统计
     */
    @GetMapping("/accuracy")
    @Operation(summary = "预测准确率统计", description = "获取预测模型的准确率统计数据")
    public Result<Map<String, Object>> getAccuracyStatistics(
            @RequestParam(required = false, defaultValue = "30") Integer days) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();

        LocalDateTime since = LocalDateTime.now().minusDays(days);
        
        // 查询已验证的预测结果
        List<PredictionResult> allPredictions = predictionResultRepository.findByCreatedAtAfter(since);
        
        // 过滤工作空间
        List<PredictionResult> predictions = allPredictions.stream()
                .filter(p -> workspaceId.equals(p.getWorkspaceId()))
                .collect(Collectors.toList());
        
        // 统计已验证的预测
        long verifiedCount = predictions.stream()
                .filter(p -> p.getVerifiedAt() != null)
                .count();
        
        long accurateCount = predictions.stream()
                .filter(p -> Boolean.TRUE.equals(p.getPredictionAccurate()))
                .count();
        
        long falsePositiveCount = predictions.stream()
                .filter(p -> p.getVerifiedAt() != null)
                .filter(p -> !Boolean.TRUE.equals(p.getActualFaultOccurred()))
                .filter(p -> "high".equalsIgnoreCase(p.getRiskLevel()) || "critical".equalsIgnoreCase(p.getRiskLevel()))
                .count();
        
        long falseNegativeCount = predictions.stream()
                .filter(p -> Boolean.TRUE.equals(p.getActualFaultOccurred()))
                .filter(p -> "low".equalsIgnoreCase(p.getRiskLevel()) || "medium".equalsIgnoreCase(p.getRiskLevel()))
                .count();
        
        // 按风险级别统计准确率
        Map<String, Map<String, Long>> accuracyByRiskLevel = new LinkedHashMap<>();
        for (String riskLevel : Arrays.asList("low", "medium", "high", "critical")) {
            List<PredictionResult> byLevel = predictions.stream()
                    .filter(p -> riskLevel.equalsIgnoreCase(p.getRiskLevel()))
                    .collect(Collectors.toList());
            
            long total = byLevel.size();
            long verified = byLevel.stream().filter(p -> p.getVerifiedAt() != null).count();
            long accurate = byLevel.stream().filter(p -> Boolean.TRUE.equals(p.getPredictionAccurate())).count();
            
            Map<String, Long> stats = new LinkedHashMap<>();
            stats.put("total", total);
            stats.put("verified", verified);
            stats.put("accurate", accurate);
            accuracyByRiskLevel.put(riskLevel, stats);
        }
        
        // 按故障类型统计
        Map<String, Long> faultTypeDistribution = predictions.stream()
                .filter(p -> p.getActualFaultType() != null)
                .collect(Collectors.groupingBy(
                        PredictionResult::getActualFaultType,
                        Collectors.counting()
                ));
        
        double accuracyRate = verifiedCount > 0 ? (double) accurateCount / verifiedCount * 100 : 0;
        
        return Result.success(Map.of(
                "totalPredictions", predictions.size(),
                "verifiedPredictions", verifiedCount,
                "accuratePredictions", accurateCount,
                "accuracyRate", Math.round(accuracyRate * 100.0) / 100.0,
                "falsePositiveCount", falsePositiveCount,
                "falseNegativeCount", falseNegativeCount,
                "accuracyByRiskLevel", accuracyByRiskLevel,
                "faultTypeDistribution", faultTypeDistribution,
                "periodDays", days
        ));
    }

    /**
     * 定时预测任务（由调度器调用）
     */
    @PostMapping("/scheduled")
    @Operation(summary = "定时预测", description = "对工作空间所有设备执行定时预测")
    public Result<Map<String, Object>> scheduledPrediction() {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();

        // TODO: 获取工作空间下所有有传感器数据的设备ID
        // 这里简化处理，实际应从sensor_data表查询distinct equipment_id
        
        return Result.success(Map.of(
                "message", "定时预测任务已触发",
                "workspaceId", workspaceId.toString()
        ));
    }

    private PredictionResultDTO toDTO(PredictionResult result) {
        // 查询设备信息
        Equipment equipment = equipmentRepository.findById(result.getEquipmentId()).orElse(null);
        
        return PredictionResultDTO.builder()
                .id(result.getId().toString())
                .equipmentId(result.getEquipmentId().toString())
                .equipmentCode(equipment != null ? equipment.getEquipmentCode() : "")
                .equipmentName(equipment != null ? equipment.getName() : "")
                .predictionType(result.getPredictionType())
                .faultProbability(result.getFaultProbability())
                .predictedFaultType(result.getPredictedFaultType())
                .remainingLifeHours(result.getRemainingLifeHours())
                .anomalyScore(result.getAnomalyScore())
                .confidence(result.getConfidence())
                .riskLevel(result.getRiskLevel())
                .createdAt(result.getCreatedAt() != null ? result.getCreatedAt().toString() : null)
                .actualFaultOccurred(result.getActualFaultOccurred())
                .actualFaultType(result.getActualFaultType())
                .predictionAccurate(result.getPredictionAccurate())
                .verifiedAt(result.getVerifiedAt() != null ? result.getVerifiedAt().toString() : null)
                .build();
    }
}
