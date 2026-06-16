package com.llmops.knowledge.service;

import com.llmops.knowledge.dto.PredictionResultDTO;
import com.llmops.knowledge.entity.Equipment;
import com.llmops.knowledge.entity.FaultCase;
import com.llmops.knowledge.entity.PredictionResult;
import com.llmops.knowledge.repository.EquipmentRepository;
import com.llmops.knowledge.repository.FaultCaseRepository;
import com.llmops.knowledge.repository.PredictionResultRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 预测性维护服务
 * 定时执行设备故障预测，并触发预警
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PredictiveMaintenanceService {

    private final FaultCaseRepository faultCaseRepository;
    private final EquipmentRepository equipmentRepository;
    private final PredictionResultRepository predictionResultRepository;
    private final PredictionService predictionService;
    private final AlertTriggerService alertTriggerService;

    @Value("${prediction.enabled:true}")
    private boolean predictionEnabled;

    @Value("${prediction.high-risk-threshold:50}")
    private double highRiskThreshold;

    /**
     * 每天凌晨1点执行全量预测分析
     */
    @Scheduled(cron = "0 0 1 * * *")
    public void dailyPredictionScan() {
        if (!predictionEnabled) {
            return;
        }
        
        log.info("开始每日预测性维护扫描...");
        
        // 获取所有活跃设备
        List<Equipment> activeEquipments = equipmentRepository.findByStatus("RUNNING");
        if (activeEquipments.isEmpty()) {
            // 如果没有RUNNING状态，获取所有设备
            activeEquipments = equipmentRepository.findAll();
        }
        
        log.info("待预测设备数量: {}", activeEquipments.size());
        
        int predictedCount = 0;
        int alertCount = 0;
        
        for (Equipment equipment : activeEquipments) {
            try {
                // 执行预测
                PredictionResultDTO result = predictionService.predictFaultProbability(equipment.getId());
                if (result != null) {
                    predictedCount++;
                    
                    // 如果高风险，触发预警
                    if ("high".equals(result.getRiskLevel()) || "critical".equals(result.getRiskLevel())) {
                        alertCount++;
                        log.warn("发现高风险设备: {} - 风险级别: {}, 故障概率: {}%",
                                equipment.getName(), result.getRiskLevel(), result.getFaultProbability());
                    }
                }
            } catch (Exception e) {
                log.error("预测设备失败: {} - {}", equipment.getId(), e.getMessage());
            }
        }
        
        log.info("每日预测扫描完成: 预测{}台设备, 发现{}台高风险", predictedCount, alertCount);
    }

    /**
     * 每4小时执行高风险设备预测
     */
    @Scheduled(cron = "0 0 */4 * * *")
    public void highRiskEquipmentScan() {
        if (!predictionEnabled) {
            return;
        }
        
        log.info("开始高风险设备扫描...");
        
        // 查询过去24小时内预测结果为高风险的设备
        LocalDateTime since = LocalDateTime.now().minusHours(24);
        List<PredictionResult> highRiskResults = predictionResultRepository
                .findByRiskLevelInAndCreatedAtAfter(Arrays.asList("high", "critical"), since);
        
        // 按设备去重
        Set<UUID> equipmentIds = highRiskResults.stream()
                .map(PredictionResult::getEquipmentId)
                .collect(Collectors.toSet());
        
        log.info("待重新预测的高风险设备: {}台", equipmentIds.size());
        
        for (UUID equipmentId : equipmentIds) {
            try {
                PredictionResultDTO result = predictionService.predictFaultProbability(equipmentId);
                if (result != null) {
                    log.info("高风险设备更新预测: {} - 风险级别: {}, 故障概率: {}%",
                            equipmentId, result.getRiskLevel(), result.getFaultProbability());
                }
            } catch (Exception e) {
                log.error("预测高风险设备失败: {}", equipmentId, e);
            }
        }
    }

    /**
     * 每周一生成预测性维护报告
     */
    @Scheduled(cron = "0 0 8 ? * MON")
    public void weeklyPredictionReport() {
        log.info("生成每周预测性维护报告...");
        
        LocalDateTime weekAgo = LocalDateTime.now().minusWeeks(1);
        
        // 统计本周预测情况
        List<PredictionResult> weeklyResults = predictionResultRepository.findByCreatedAtAfter(weekAgo);
        
        long totalPredictions = weeklyResults.size();
        long criticalCount = weeklyResults.stream().filter(r -> "critical".equals(r.getRiskLevel())).count();
        long highCount = weeklyResults.stream().filter(r -> "high".equals(r.getRiskLevel())).count();
        long mediumCount = weeklyResults.stream().filter(r -> "medium".equals(r.getRiskLevel())).count();
        long lowCount = weeklyResults.stream().filter(r -> "low".equals(r.getRiskLevel())).count();
        
        log.info("本周预测报告: 总计={}, 紧急={}, 高风险={}, 中风险={}, 低风险={}",
                totalPredictions, criticalCount, highCount, mediumCount, lowCount);
        
        // TODO: 可以发送邮件或站内消息通知
    }

    /**
     * 手动触发指定设备的预测
     */
    public PredictionResultDTO predictEquipment(UUID equipmentId) {
        log.info("手动触发设备预测: {}", equipmentId);
        return predictionService.predictFaultProbability(equipmentId);
    }

    /**
     * 批量预测设备
     */
    public List<PredictionResultDTO> predictEquipments(List<UUID> equipmentIds) {
        log.info("批量预测设备: {}台", equipmentIds.size());
        return predictionService.predictBatch(equipmentIds);
    }

    /**
     * 基于历史故障计算风险评分
     */
    private Map<UUID, Long> calculateRiskScores(List<FaultCase> cases) {
        return cases.stream()
            .collect(Collectors.groupingBy(FaultCase::getEquipmentId, Collectors.counting()));
    }
}
