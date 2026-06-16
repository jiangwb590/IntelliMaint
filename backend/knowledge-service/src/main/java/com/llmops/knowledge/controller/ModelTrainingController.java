package com.llmops.knowledge.controller;

import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.Result;
import com.llmops.common.result.ResultCode;
import com.llmops.common.web.context.AppRequestContextHolder;
import com.llmops.knowledge.entity.MLModel;
import com.llmops.knowledge.repository.MLModelRepository;
import com.llmops.knowledge.service.ModelMonitoringService;
import com.llmops.knowledge.service.ModelTrainingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * ML模型训练管理接口
 */
@RestController
@RequestMapping("/ml")
@RequiredArgsConstructor
@Tag(name = "ML模型管理", description = "机器学习模型训练与管理")
public class ModelTrainingController {

    private final ModelTrainingService modelTrainingService;
    private final ModelMonitoringService modelMonitoringService;
    private final MLModelRepository mlModelRepository;

    /**
     * 训练故障预测模型
     */
    @PostMapping("/train")
    @Operation(summary = "训练故障预测模型")
    public Result<Map<String, Object>> trainModel(
            @RequestBody(required = false) Map<String, String> body
    ) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();

        String modelName = body != null ? body.getOrDefault("modelName", "fault_prediction") : "fault_prediction";

        try {
            MLModel model = modelTrainingService.trainModel(workspaceId, modelName);
            return Result.success(toModelMap(model));
        } catch (Exception e) {
            throw new BusinessException(ResultCode.ERROR, "模型训练失败: " + e.getMessage());
        }
    }

    /**
     * 获取训练数据统计
     */
    @GetMapping("/training-stats")
    @Operation(summary = "获取训练数据统计")
    public Result<Map<String, Object>> getTrainingStats() {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(modelTrainingService.getTrainingDataStats(workspaceId));
    }

    /**
     * 获取模型列表
     */
    @GetMapping("/models")
    @Operation(summary = "获取模型列表")
    public Result<List<Map<String, Object>>> listModels() {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        List<MLModel> models = mlModelRepository.findByWorkspaceId(workspaceId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (MLModel model : models) {
            result.add(toModelMap(model));
        }
        return Result.success(result);
    }

    /**
     * 获取激活的模型
     */
    @GetMapping("/models/active")
    @Operation(summary = "获取当前激活的模型")
    public Result<Map<String, Object>> getActiveModel() {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        Optional<MLModel> modelOpt = mlModelRepository.findActiveModel(workspaceId);
        if (modelOpt.isEmpty()) {
            return Result.success(null);
        }
        return Result.success(toModelMap(modelOpt.get()));
    }

    /**
     * 激活模型
     */
    @PostMapping("/models/{id}/activate")
    @Operation(summary = "激活指定模型")
    public Result<Void> activateModel(@PathVariable UUID id) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        MLModel model = requireModelInWorkspace(id, workspaceId);

        // 停用其他模型
        mlModelRepository.deactivateOtherModels(workspaceId, model.getModelName());

        // 激活当前模型
        model.setIsActive(true);
        mlModelRepository.save(model);

        return Result.success();
    }

    /**
     * 删除模型
     */
    @DeleteMapping("/models/{id}")
    @Operation(summary = "删除模型")
    public Result<Void> deleteModel(@PathVariable UUID id) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        MLModel model = requireModelInWorkspace(id, workspaceId);
        mlModelRepository.delete(model);
        return Result.success();
    }

    /**
     * 获取模型监控仪表盘
     */
    @GetMapping("/monitoring/dashboard")
    @Operation(summary = "获取模型监控仪表盘")
    public Result<Map<String, Object>> getMonitoringDashboard() {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(modelMonitoringService.getMonitoringDashboard(workspaceId));
    }

    /**
     * 评估模型健康状态
     */
    @GetMapping("/models/{id}/health")
    @Operation(summary = "评估模型健康状态")
    public Result<Map<String, Object>> evaluateModelHealth(@PathVariable UUID id) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        MLModel model = requireModelInWorkspace(id, workspaceId);
        ModelMonitoringService.ModelHealthReport report =
                modelMonitoringService.evaluateModelHealth(model);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("modelId", report.modelId.toString());
        result.put("originalAccuracy", report.originalAccuracy);
        result.put("currentAccuracy", report.currentAccuracy);
        result.put("accuracyDrop", report.accuracyDrop);
        result.put("status", report.status);
        result.put("retrainReason", report.retrainReason);
        result.put("recentPredictions", report.recentPredictionCount);

        return Result.success(result);
    }

    /**
     * 检测模型漂移
     */
    @GetMapping("/models/{id}/drift")
    @Operation(summary = "检测模型漂移")
    public Result<Map<String, Object>> detectDrift(@PathVariable UUID id) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        MLModel model = requireModelInWorkspace(id, workspaceId);
        ModelMonitoringService.DriftReport report =
                modelMonitoringService.detectDrift(model);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("modelId", report.modelId.toString());
        result.put("dataDriftScore", report.dataDriftScore);
        result.put("conceptDriftScore", report.conceptDriftScore);
        result.put("needsAction", report.needsAction);

        return Result.success(result);
    }

    private MLModel requireModelInWorkspace(UUID id, UUID workspaceId) {
        Optional<MLModel> modelOpt = mlModelRepository.findById(id);
        if (modelOpt.isEmpty()) {
            throw new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "模型不存在");
        }
        MLModel model = modelOpt.get();
        if (!workspaceId.equals(model.getWorkspaceId())) {
            throw new BusinessException(ResultCode.ACCESS_DENIED, "无权操作此模型");
        }
        return model;
    }

    private Map<String, Object> toModelMap(MLModel model) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", model.getId().toString());
        map.put("modelName", model.getModelName());
        map.put("modelType", model.getModelType());
        map.put("version", model.getVersion());
        map.put("trainingSamples", model.getTrainingSamples());
        map.put("trainingAccuracy", model.getTrainingAccuracy());
        map.put("validationAccuracy", model.getValidationAccuracy());
        map.put("featureImportance", model.getFeatureImportance());
        map.put("status", model.getStatus());
        map.put("isActive", model.getIsActive());
        map.put("trainedAt", model.getTrainedAt() != null ? model.getTrainedAt().toString() : null);
        map.put("createdAt", model.getCreatedAt() != null ? model.getCreatedAt().toString() : null);
        return map;
    }
}
