package com.llmops.integration.service;

import com.llmops.integration.entity.TechnicianEntity;
import com.llmops.integration.entity.WorkOrderEntity;
import com.llmops.integration.repository.TechnicianRepository;
import com.llmops.integration.repository.WorkOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * AI智能派工推荐服务
 * 
 * 基于历史数据和AI分析，为工单推荐最优技术人员
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AIDispatchRecommendationService {

    private final TechnicianRepository technicianRepository;
    private final WorkOrderRepository workOrderRepository;

    /**
     * 获取工单的AI派工推荐
     */
    public DispatchRecommendation recommend(UUID workspaceId, UUID workOrderId) {
        // 获取工单信息
        WorkOrderEntity workOrder = workOrderRepository.findById(workOrderId)
                .orElseThrow(() -> new IllegalArgumentException("工单不存在"));

        // 获取可用技术人员
        List<TechnicianEntity> availableTechnicians = technicianRepository.findByWorkspaceId(workspaceId).stream()
                .filter(t -> t.getStatus() == TechnicianEntity.WorkStatus.AVAILABLE)
                .collect(Collectors.toList());

        if (availableTechnicians.isEmpty()) {
            return DispatchRecommendation.builder()
                    .workOrderId(workOrderId)
                    .hasRecommendation(false)
                    .reason("当前没有可用的技术人员")
                    .build();
        }

        // 计算每个技术人员的匹配度
        List<TechnicianMatch> matches = availableTechnicians.stream()
                .map(t -> calculateMatch(t, workOrder))
                .sorted(Comparator.comparing(TechnicianMatch::getMatchScore).reversed())
                .collect(Collectors.toList());

        // 选择最佳匹配
        TechnicianMatch bestMatch = matches.get(0);
        
        return DispatchRecommendation.builder()
                .workOrderId(workOrderId)
                .workOrderTitle(workOrder.getDescription())
                .hasRecommendation(true)
                .recommendedTechnicianId(bestMatch.getTechnicianId())
                .recommendedTechnicianName(bestMatch.getTechnicianName())
                .matchScore(bestMatch.getMatchScore())
                .matchReasons(bestMatch.getMatchReasons())
                .estimatedDuration(bestMatch.getEstimatedDuration())
                .estimatedStartTime(calculateEstimatedStartTime(bestMatch))
                .estimatedEndTime(calculateEstimatedEndTime(bestMatch))
                .alternativeTechnicians(matches.stream()
                        .skip(1)
                        .limit(2)
                        .map(m -> AlternativeTechnician.builder()
                                .technicianId(m.getTechnicianId())
                                .technicianName(m.getTechnicianName())
                                .matchScore(m.getMatchScore())
                                .build())
                        .collect(Collectors.toList()))
                .build();
    }

    /**
     * 批量获取多个工单的推荐
     */
    public List<DispatchRecommendation> batchRecommend(UUID workspaceId, List<UUID> workOrderIds) {
        return workOrderIds.stream()
                .map(id -> recommend(workspaceId, id))
                .collect(Collectors.toList());
    }

    /**
     * 计算技术人员匹配度
     */
    private TechnicianMatch calculateMatch(TechnicianEntity technician, WorkOrderEntity workOrder) {
        List<String> matchReasons = new ArrayList<>();
        double score = 0.0;

        // 1. 技能匹配 (权重: 40%)
        double skillScore = calculateSkillMatch(technician, workOrder);
        score += skillScore * 0.4;
        if (skillScore > 0.8) {
            matchReasons.add("专业技能匹配度高");
        }

        // 2. 历史成功率 (权重: 30%)
        double successRate = calculateHistoricalSuccessRate(technician, workOrder);
        score += successRate * 0.3;
        if (successRate > 0.85) {
            matchReasons.add("同类故障成功率高(" + String.format("%.0f", successRate * 100) + "%)");
        }

        // 3. 工作效率 (权重: 15%)
        double efficiencyScore = calculateEfficiencyScore(technician);
        score += efficiencyScore * 0.15;
        if (efficiencyScore > 0.8) {
            matchReasons.add("平均修复时间短");
        }

        // 4. 当前负载 (权重: 10%)
        double loadScore = calculateLoadScore(technician);
        score += loadScore * 0.10;
        if (loadScore > 0.9) {
            matchReasons.add("当前无其他任务");
        }

        // 5. 位置因素 (权重: 5%)
        double locationScore = calculateLocationScore(technician, workOrder);
        score += locationScore * 0.05;

        // 计算预估时长
        Integer estimatedMinutes = estimateDuration(technician, workOrder);

        return TechnicianMatch.builder()
                .technicianId(technician.getId())
                .technicianName(technician.getName())
                .matchScore(BigDecimal.valueOf(score).setScale(2, RoundingMode.HALF_UP).doubleValue())
                .matchReasons(matchReasons)
                .estimatedDuration(estimatedMinutes)
                .successRate(successRate)
                .efficiencyScore(efficiencyScore)
                .build();
    }

    /**
     * 计算技能匹配度
     */
    private double calculateSkillMatch(TechnicianEntity technician, WorkOrderEntity workOrder) {
        String team = technician.getTeam();
        if (team == null) return 0.5;

        // 从工单标题中识别故障类型
        String title = workOrder.getDescription() != null ? workOrder.getDescription().toLowerCase() : "";
        
        if (title.contains("液压") && team.contains("液压")) return 1.0;
        if (title.contains("电气") || title.contains("电控")) {
            if (team.contains("电气") || team.contains("机电")) return 1.0;
        }
        if (title.contains("机械") || title.contains("轴承") || title.contains("主轴")) {
            if (team.contains("机械") || team.contains("机电")) return 1.0;
        }
        if (title.contains("焊接")) {
            if (team.contains("焊接")) return 1.0;
        }
        if (title.contains("注塑")) {
            if (team.contains("注塑")) return 1.0;
        }
        if (title.contains("agv") || title.contains("导航")) {
            if (team.contains("自动化") || team.contains("电气")) return 0.9;
        }
        
        // 通用匹配
        if (team.contains("机电")) return 0.7;
        return 0.5;
    }

    /**
     * 计算历史成功率
     */
    private double calculateHistoricalSuccessRate(TechnicianEntity technician, WorkOrderEntity workOrder) {
        List<WorkOrderEntity> completedOrders = workOrderRepository.findByAssignedTechnicianId(technician.getId()).stream()
                .filter(wo -> wo.getStatus() == WorkOrderEntity.WorkOrderStatus.COMPLETED 
                        || wo.getStatus() == WorkOrderEntity.WorkOrderStatus.VERIFIED)
                .collect(Collectors.toList());

        if (completedOrders.isEmpty()) {
            return 0.75; // 默认值
        }

        // 计算成功率
        long successful = completedOrders.stream()
                .filter(wo -> wo.getResult() != null && wo.getResult().isSuccessful())
                .count();

        return (double) successful / completedOrders.size();
    }

    /**
     * 计算工作效率分数
     */
    private double calculateEfficiencyScore(TechnicianEntity technician) {
        List<WorkOrderEntity> completedOrders = workOrderRepository.findByAssignedTechnicianId(technician.getId()).stream()
                .filter(wo -> wo.getActualStartTime() != null && wo.getActualEndTime() != null)
                .collect(Collectors.toList());

        if (completedOrders.isEmpty()) {
            return 0.7;
        }

        // 计算平均修复时间
        double avgDuration = completedOrders.stream()
                .mapToDouble(wo -> Duration.between(wo.getActualStartTime(), wo.getActualEndTime()).toMinutes())
                .average()
                .orElse(120);

        // 标准化：120分钟为基准，越短分数越高
        if (avgDuration <= 60) return 1.0;
        if (avgDuration <= 90) return 0.9;
        if (avgDuration <= 120) return 0.8;
        if (avgDuration <= 180) return 0.7;
        return 0.6;
    }

    /**
     * 计算负载分数
     */
    private double calculateLoadScore(TechnicianEntity technician) {
        if (technician.getStatus() == TechnicianEntity.WorkStatus.AVAILABLE) {
            return 1.0;
        } else if (technician.getStatus() == TechnicianEntity.WorkStatus.BUSY) {
            return 0.3;
        }
        return 0.0;
    }

    /**
     * 计算位置分数
     */
    private double calculateLocationScore(TechnicianEntity technician, WorkOrderEntity workOrder) {
        // 简化实现：假设在同一区域
        return 0.8;
    }

    /**
     * 估算修复时长
     */
    private Integer estimateDuration(TechnicianEntity technician, WorkOrderEntity workOrder) {
        // 基础时长根据工单类型估算
        int baseDuration = 120; // 默认2小时
        
        String title = workOrder.getDescription() != null ? workOrder.getDescription().toLowerCase() : "";
        if (title.contains("更换") || title.contains("保养")) {
            baseDuration = 90;
        } else if (title.contains("调试") || title.contains("诊断")) {
            baseDuration = 60;
        } else if (title.contains("大修") || title.contains("改造")) {
            baseDuration = 240;
        }

        // 根据技师效率因子调整
        Double efficiencyFactor = technician.getEfficiencyFactor();
        if (efficiencyFactor != null && efficiencyFactor > 1.0) {
            baseDuration = (int) (baseDuration / efficiencyFactor); // 效率高，时间短
        }

        return baseDuration;
    }

    /**
     * 计算预估开始时间
     */
    private LocalDateTime calculateEstimatedStartTime(TechnicianMatch match) {
        return LocalDateTime.now().plusMinutes(30); // 假设30分钟后开始
    }

    /**
     * 计算预估结束时间
     */
    private LocalDateTime calculateEstimatedEndTime(TechnicianMatch match) {
        return calculateEstimatedStartTime(match).plusMinutes(match.getEstimatedDuration());
    }

    // ==================== DTO类 ====================

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class DispatchRecommendation {
        private UUID workOrderId;
        private String workOrderTitle;
        private boolean hasRecommendation;
        private UUID recommendedTechnicianId;
        private String recommendedTechnicianName;
        private Double matchScore;
        private List<String> matchReasons;
        private Integer estimatedDuration;
        private LocalDateTime estimatedStartTime;
        private LocalDateTime estimatedEndTime;
        private List<AlternativeTechnician> alternativeTechnicians;
        private String reason;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class TechnicianMatch {
        private UUID technicianId;
        private String technicianName;
        private Double matchScore;
        private List<String> matchReasons;
        private Integer estimatedDuration;
        private Double successRate;
        private Double efficiencyScore;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class AlternativeTechnician {
        private UUID technicianId;
        private String technicianName;
        private Double matchScore;
    }
}
