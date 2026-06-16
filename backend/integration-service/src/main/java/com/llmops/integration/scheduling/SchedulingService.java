package com.llmops.integration.scheduling;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 智能排程服务
 * 
 * 实现维护任务的智能排程算法
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SchedulingService {

    // 存储最近的排程结果（简单实现，生产环境应使用数据库）
    private MaintenanceSchedule latestSchedule = null;

    /**
     * 执行智能排程
     * 
     * @param tasks 待排程任务列表
     * @param technicians 可用技术人员列表
     * @param parameters 排程参数
     * @return 排程结果
     */
    public MaintenanceSchedule schedule(
            List<MaintenanceTask> tasks,
            List<Technician> technicians,
            MaintenanceSchedule.SchedulingParameters parameters) {
        
        log.info("[SchedulingService] Starting scheduling for {} tasks with {} technicians", 
                tasks.size(), technicians.size());
        
        LocalDateTime now = LocalDateTime.now();
        
        // 1. 计算任务紧急度并排序
        for (MaintenanceTask task : tasks) {
            task.calculateUrgencyScore(now);
        }
        
        // 按紧急度降序排序
        List<MaintenanceTask> sortedTasks = tasks.stream()
                .sorted(Comparator.comparingDouble(MaintenanceTask::getUrgencyScore).reversed())
                .collect(Collectors.toList());
        
        // 2. 初始化排程结果
        List<MaintenanceSchedule.ScheduleItem> scheduledItems = new ArrayList<>();
        List<MaintenanceSchedule.UnscheduledTask> unscheduledTasks = new ArrayList<>();
        
        // 3. 技术人员可用性追踪
        Map<UUID, List<TimeSlot>> technicianAvailability = initializeAvailability(
                technicians, now, parameters);
        
        // 4. 贪心算法排程
        for (MaintenanceTask task : sortedTasks) {
            SchedulingResult result = scheduleTask(
                    task, technicians, technicianAvailability, parameters, now);
            
            if (result.success) {
                scheduledItems.add(result.item);
                // 更新技术人员可用性
                updateTimeSlots(technicianAvailability, result.technicianId, 
                        result.startTime, result.endTime);
            } else {
                unscheduledTasks.add(MaintenanceSchedule.UnscheduledTask.builder()
                        .taskId(task.getId())
                        .taskCode(task.getCode())
                        .taskName(task.getName())
                        .reason(result.failureReason)
                        .missingResources(result.missingResources)
                        .build());
            }
        }
        
        // 5. 构建排程结果
        MaintenanceSchedule schedule = MaintenanceSchedule.builder()
                .id(UUID.randomUUID())
                .name("维护排程-" + now.toLocalDate())
                .scheduleDate(now)
                .startTime(now)
                .endTime(now.plusHours(8))
                .status(MaintenanceSchedule.ScheduleStatus.DRAFT)
                .items(scheduledItems)
                .unscheduledTasks(unscheduledTasks)
                .statistics(calculateStatistics(tasks, scheduledItems, technicians))
                .parameters(parameters)
                .createdAt(now)
                .updatedAt(now)
                .build();
        
        // 保存排程结果
        this.latestSchedule = schedule;
        
        log.info("[SchedulingService] Scheduling completed: {} scheduled, {} unscheduled", 
                scheduledItems.size(), unscheduledTasks.size());
        
        return schedule;
    }

    /**
     * 获取最新的排程结果
     */
    public MaintenanceSchedule getLatestSchedule() {
        return latestSchedule;
    }

    /**
     * 获取已排程的任务ID列表
     */
    public Set<UUID> getScheduledTaskIds() {
        if (latestSchedule == null || latestSchedule.getItems() == null) {
            return Collections.emptySet();
        }
        return latestSchedule.getItems().stream()
                .map(MaintenanceSchedule.ScheduleItem::getTaskId)
                .collect(Collectors.toSet());
    }

    /**
     * 清除排程结果
     */
    public void clearSchedule() {
        this.latestSchedule = null;
    }
    
    /**
     * 智能推荐技术人员
     * 综合考虑技能匹配度、当前工作量、任务紧急程度等因素
     */
    public TechnicianRecommendation recommendTechnician(
            MaintenanceTask task,
            List<Technician> technicians,
            LocalDateTime now) {
        
        log.info("[SchedulingService] Recommending technician for task: {}", task.getName());
        
        // 计算每个技术人员的推荐分数
        List<TechnicianScore> scores = new ArrayList<>();
        
        for (Technician technician : technicians) {
            if (technician.getStatus() != Technician.WorkStatus.AVAILABLE) {
                continue;
            }
            
            double score = 0.0;
            List<String> reasons = new ArrayList<>();
            
            // 1. 技能匹配度 (0-40分)
            double skillScore = calculateSkillMatchScore(task, technician);
            score += skillScore;
            if (skillScore >= 30) {
                reasons.add("技能高度匹配");
            } else if (skillScore >= 15) {
                reasons.add("技能基本匹配");
            }
            
            // 2. 工作量均衡 (0-25分)
            double workloadScore = calculateWorkloadScore(technician, now);
            score += workloadScore;
            if (workloadScore >= 20) {
                reasons.add("工作量适中");
            } else if (workloadScore < 10) {
                reasons.add("工作量较大");
            }
            
            // 3. 效率因素 (0-15分)
            double efficiencyScore = ("".equals(technician.getEfficiencyFactor())
                    ? technician.getEfficiencyFactor() * 15 
                    : 10);
            score += efficiencyScore;
            
            // 4. 位置因素 (0-10分)
            double locationScore = calculateLocationScore(task, technician);
            score += locationScore;
            if (locationScore >= 8) {
                reasons.add("位置相近");
            }
            
            // 5. 紧急任务优先分配给高级技术人员 (0-10分)
            if (task.getPriority() == MaintenanceTask.Priority.CRITICAL 
                    || task.getPriority() == MaintenanceTask.Priority.HIGH) {
                double priorityScore = calculatePriorityScore(technician);
                score += priorityScore;
                if (priorityScore >= 8) {
                    reasons.add("适合紧急任务");
                }
            }
            
            scores.add(new TechnicianScore(technician, score, reasons));
        }
        
        if (scores.isEmpty()) {
            return TechnicianRecommendation.builder()
                    .success(false)
                    .message("没有可用的技术人员")
                    .build();
        }
        
        // 按分数排序
        scores.sort(Comparator.comparingDouble(TechnicianScore::getScore).reversed());
        
        TechnicianScore best = scores.get(0);
        
        return TechnicianRecommendation.builder()
                .success(true)
                .recommendedTechnician(best.technician)
                .score(best.score)
                .reasons(best.reasons)
                .alternatives(scores.stream()
                        .skip(1)
                        .limit(2)
                        .map(s -> TechnicianRecommendation.Alternative.builder()
                                .technician(s.technician)
                                .score(s.score)
                                .build())
                        .collect(Collectors.toList()))
                .build();
    }
    
    /**
     * 计算技能匹配分数
     */
    private double calculateSkillMatchScore(MaintenanceTask task, Technician technician) {
        if (task.getRequiredSkills() == null || task.getRequiredSkills().isEmpty()) {
            return 25; // 无技能要求，给中等分数
        }
        
        int matchedSkills = 0;
        int totalSkills = task.getRequiredSkills().size();
        
        for (String requiredSkill : task.getRequiredSkills()) {
            if (technician.hasRequiredSkill(requiredSkill, Technician.Skill.SkillLevel.JUNIOR)) {
                matchedSkills++;
                // 高级技能加成
                if (technician.hasRequiredSkill(requiredSkill, Technician.Skill.SkillLevel.SENIOR)) {
                    matchedSkills += 0.5;
                }
            }
        }
        
        return (matchedSkills / totalSkills) * 40;
    }
    
    /**
     * 计算工作量均衡分数（工作量越少分数越高）
     */
    private double calculateWorkloadScore(Technician technician, LocalDateTime now) {
        int workedMinutes = "".equals(technician.getEfficiencyFactor())
                ? technician.getTodayWorkedMinutes() 
                : 0;
        int maxMinutes = "".equals(technician.getEfficiencyFactor())
                ? technician.getMaxDailyWorkMinutes() 
                : 480;
        
        double utilization = (double) workedMinutes / maxMinutes;
        
        // 利用率越低分数越高
        if (utilization < 0.3) {
            return 25;
        } else if (utilization < 0.5) {
            return 20;
        } else if (utilization < 0.7) {
            return 15;
        } else if (utilization < 0.9) {
            return 8;
        } else {
            return 0;
        }
    }
    
    /**
     * 计算位置分数（位置越近分数越高）
     */
    private double calculateLocationScore(MaintenanceTask task, Technician technician) {
        if (task.getEquipmentLocation() == null || technician.getCurrentLocation() == null) {
            return 5; // 无位置信息，给中等分数
        }
        
        // 简化处理：相同位置给满分
        if (task.getEquipmentLocation().equals(technician.getCurrentLocation())) {
            return 10;
        }
        
        // 可以扩展为实际距离计算
        return 3;
    }
    
    /**
     * 计算优先级分数（高级技术人员适合紧急任务）
     */
    private double calculatePriorityScore(Technician technician) {
        if (technician.getSkills() == null) {
            return 5;
        }
        
        // 检查是否有高级技能
        boolean hasSeniorSkill = technician.getSkills().stream()
                .anyMatch(s -> s.getLevel() == Technician.Skill.SkillLevel.SENIOR 
                        || s.getLevel() == Technician.Skill.SkillLevel.EXPERT);
        
        return hasSeniorSkill ? 10 : 5;
    }

    /**
     * 为单个任务寻找最佳排程
     */
    private SchedulingResult scheduleTask(
            MaintenanceTask task,
            List<Technician> technicians,
            Map<UUID, List<TimeSlot>> technicianAvailability,
            MaintenanceSchedule.SchedulingParameters parameters,
            LocalDateTime now) {
        
        SchedulingResult result = new SchedulingResult();
        
        // 找到匹配技能的技术人员
        List<Technician> matchingTechnicians = findMatchingTechnicians(task, technicians);
        
        if (matchingTechnicians.isEmpty()) {
            result.success = false;
            result.failureReason = "没有具备所需技能的技术人员";
            result.missingResources = task.getRequiredSkills();
            return result;
        }
        
        // 检查备件可用性
        List<String> missingParts = checkPartsAvailability(task);
        if (!missingParts.isEmpty() && parameters.isConsiderSkillMatch()) {
            result.success = false;
            result.failureReason = "缺少必要备件";
            result.missingResources = missingParts;
            return result;
        }
        
        // 寻找最佳时间槽
        TimeSlotAssignment bestAssignment = null;
        
        for (Technician technician : matchingTechnicians) {
            List<TimeSlot> availableSlots = technicianAvailability.get(technician.getId());
            
            if (availableSlots == null || availableSlots.isEmpty()) {
                continue;
            }
            
            // 计算调整后的任务时长
            int adjustedDuration = technician.getAdjustedDuration(task.getEstimatedDurationMinutes());
            
            // 寻找最早可用时间槽
            for (TimeSlot slot : availableSlots) {
                if (slot.durationMinutes >= adjustedDuration) {
                    LocalDateTime startTime = slot.startTime;
                    LocalDateTime endTime = startTime.plusMinutes(adjustedDuration);
                    
                    // 检查是否满足任务约束
                    if (task.getEarliestStartTime() != null && startTime.isBefore(task.getEarliestStartTime())) {
                        continue;
                    }
                    if (task.getLatestEndTime() != null && endTime.isAfter(task.getLatestEndTime())) {
                        continue;
                    }
                    
                    // 检查维护窗口
                    if (task.getMaintenanceWindows() != null && !isInMaintenanceWindow(startTime, endTime, task.getMaintenanceWindows())) {
                        continue;
                    }
                    
                    // 记录候选方案
                    if (bestAssignment == null || startTime.isBefore(bestAssignment.startTime)) {
                        bestAssignment = new TimeSlotAssignment();
                        bestAssignment.technician = technician;
                        bestAssignment.startTime = startTime;
                        bestAssignment.endTime = endTime;
                    }
                    
                    break; // 找到该技术人员的最早时间槽
                }
            }
        }
        
        if (bestAssignment == null) {
            result.success = false;
            result.failureReason = "没有可用的排程时间槽";
            return result;
        }
        
        // 创建排程项
        MaintenanceSchedule.ScheduleItem item = MaintenanceSchedule.ScheduleItem.builder()
                .taskId(task.getId())
                .taskCode(task.getCode())
                .taskName(task.getName())
                .priority(task.getPriority())
                .technicianId(bestAssignment.technician.getId())
                .technicianName(bestAssignment.technician.getName())
                .plannedStartTime(bestAssignment.startTime)
                .plannedEndTime(bestAssignment.endTime)
                .location(task.getEquipmentLocation())
                .requiredParts(task.getRequiredParts() != null 
                        ? task.getRequiredParts().stream().map(PartRequirement::getPartName).collect(Collectors.toList())
                        : null)
                .urgencyScore(task.getUrgencyScore())
                .build();
        
        result.success = true;
        result.item = item;
        result.technicianId = bestAssignment.technician.getId();
        result.startTime = bestAssignment.startTime;
        result.endTime = bestAssignment.endTime;
        
        return result;
    }

    /**
     * 查找匹配技能的技术人员
     */
    private List<Technician> findMatchingTechnicians(MaintenanceTask task, List<Technician> technicians) {
        if (task.getRequiredSkills() == null || task.getRequiredSkills().isEmpty()) {
            return technicians; // 无技能要求，所有人员都可
        }
        
        return technicians.stream()
                .filter(t -> {
                    for (String requiredSkill : task.getRequiredSkills()) {
                        if (!t.hasRequiredSkill(requiredSkill, Technician.Skill.SkillLevel.JUNIOR)) {
                            return false;
                        }
                    }
                    return true;
                })
                .collect(Collectors.toList());
    }

    /**
     * 检查备件可用性
     */
    private List<String> checkPartsAvailability(MaintenanceTask task) {
        // TODO: 实现真实的备件库存检查
        // 这里简化处理，假设所有备件都可用
        return Collections.emptyList();
    }

    /**
     * 检查时间是否在维护窗口内
     */
    private boolean isInMaintenanceWindow(LocalDateTime start, LocalDateTime end, List<TimeWindow> windows) {
        LocalDateTime current = start;
        while (current.isBefore(end)) {
            boolean inWindow = false;
            for (TimeWindow window : windows) {
                if (window.isApplicableAt(current)) {
                    inWindow = true;
                    break;
                }
            }
            if (!inWindow) {
                return false;
            }
            current = current.plusMinutes(30);
        }
        return true;
    }

    /**
     * 初始化技术人员可用性
     */
    private Map<UUID, List<TimeSlot>> initializeAvailability(
            List<Technician> technicians,
            LocalDateTime startTime,
            MaintenanceSchedule.SchedulingParameters parameters) {
        
        Map<UUID, List<TimeSlot>> availability = new HashMap<>();
        
        // 创建一天的时间槽（8小时工作日）
        LocalDateTime workDayEnd = startTime.plusHours(8);
        
        for (Technician technician : technicians) {
            if (technician.getStatus() == Technician.WorkStatus.AVAILABLE) {
                List<TimeSlot> slots = new ArrayList<>();
                
                // 考虑已分配任务
                if (technician.getAssignedTasks() != null) {
                    LocalDateTime slotStart = startTime;
                    for (Technician.AssignedTask assigned : technician.getAssignedTasks()) {
                        if (assigned.getScheduledStartTime().isAfter(slotStart)) {
                            slots.add(new TimeSlot(
                                    slotStart, 
                                    assigned.getScheduledStartTime(),
                                    (int) Duration.between(slotStart, assigned.getScheduledStartTime()).toMinutes()
                            ));
                        }
                        slotStart = assigned.getScheduledEndTime();
                    }
                    if (slotStart.isBefore(workDayEnd)) {
                        slots.add(new TimeSlot(
                                slotStart, 
                                workDayEnd,
                                (int) Duration.between(slotStart, workDayEnd).toMinutes()
                        ));
                    }
                } else {
                    slots.add(new TimeSlot(startTime, workDayEnd, 8 * 60));
                }
                
                availability.put(technician.getId(), slots);
            }
        }
        
        return availability;
    }

    /**
     * 更新时间槽
     */
    private void updateTimeSlots(
            Map<UUID, List<TimeSlot>> availability,
            UUID technicianId,
            LocalDateTime startTime,
            LocalDateTime endTime) {
        
        List<TimeSlot> slots = availability.get(technicianId);
        if (slots == null) return;
        
        List<TimeSlot> newSlots = new ArrayList<>();
        for (TimeSlot slot : slots) {
            if (slot.startTime.isBefore(startTime)) {
                // 时间槽在任务开始前
                if (slot.endTime.isAfter(startTime)) {
                    newSlots.add(new TimeSlot(
                            slot.startTime,
                            startTime,
                            (int) Duration.between(slot.startTime, startTime).toMinutes()
                    ));
                } else {
                    newSlots.add(slot);
                }
            } else if (slot.startTime.isAfter(endTime) || slot.startTime.equals(endTime)) {
                // 时间槽在任务结束后
                newSlots.add(slot);
            } else if (slot.endTime.isAfter(endTime)) {
                // 时间槽跨越任务结束时间
                newSlots.add(new TimeSlot(
                        endTime,
                        slot.endTime,
                        (int) Duration.between(endTime, slot.endTime).toMinutes()
                ));
            }
        }
        
        availability.put(technicianId, newSlots);
    }

    /**
     * 计算排程统计
     */
    private MaintenanceSchedule.ScheduleStatistics calculateStatistics(
            List<MaintenanceTask> allTasks,
            List<MaintenanceSchedule.ScheduleItem> scheduledItems,
            List<Technician> technicians) {
        
        int totalWorkMinutes = scheduledItems.stream()
                .mapToInt(item -> (int) Duration.between(
                        item.getPlannedStartTime(), 
                        item.getPlannedEndTime()).toMinutes())
                .sum();
        
        int maxWorkMinutes = technicians.size() * 8 * 60;
        double utilization = maxWorkMinutes > 0 ? (double) totalWorkMinutes / maxWorkMinutes : 0;
        
        int criticalCount = (int) scheduledItems.stream()
                .filter(item -> item.getPriority() == MaintenanceTask.Priority.CRITICAL)
                .count();
        
        int highCount = (int) scheduledItems.stream()
                .filter(item -> item.getPriority() == MaintenanceTask.Priority.HIGH)
                .count();
        
        return MaintenanceSchedule.ScheduleStatistics.builder()
                .totalTasks(allTasks.size())
                .scheduledTasks(scheduledItems.size())
                .unscheduledTasks(allTasks.size() - scheduledItems.size())
                .totalTechnicians(technicians.size())
                .activeTechnicians((int) scheduledItems.stream()
                        .map(MaintenanceSchedule.ScheduleItem::getTechnicianId)
                        .distinct()
                        .count())
                .totalWorkMinutes(totalWorkMinutes)
                .averageUtilization(utilization)
                .criticalTasksScheduled(criticalCount)
                .highPriorityTasksScheduled(highCount)
                .build();
    }

    // ==================== 内部类 ====================

    private static class TimeSlot {
        LocalDateTime startTime;
        LocalDateTime endTime;
        int durationMinutes;

        TimeSlot(LocalDateTime startTime, LocalDateTime endTime, int durationMinutes) {
            this.startTime = startTime;
            this.endTime = endTime;
            this.durationMinutes = durationMinutes;
        }
    }

    private static class SchedulingResult {
        boolean success;
        MaintenanceSchedule.ScheduleItem item;
        UUID technicianId;
        LocalDateTime startTime;
        LocalDateTime endTime;
        String failureReason;
        List<String> missingResources;
    }

    private static class TimeSlotAssignment {
        Technician technician;
        LocalDateTime startTime;
        LocalDateTime endTime;
    }
    
    /**
     * 技术人员推荐结果
     */
    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class TechnicianRecommendation {
        private boolean success;
        private String message;
        private Technician recommendedTechnician;
        private double score;
        private List<String> reasons;
        private List<Alternative> alternatives;
        
        @lombok.Data
        @lombok.Builder
        @lombok.NoArgsConstructor
        @lombok.AllArgsConstructor
        public static class Alternative {
            private Technician technician;
            private double score;
        }
    }
    
    /**
     * 技术人员评分
     */
    private static class TechnicianScore {
        Technician technician;
        double score;
        List<String> reasons;
        
        TechnicianScore(Technician technician, double score, List<String> reasons) {
            this.technician = technician;
            this.score = score;
            this.reasons = reasons;
        }
        
        double getScore() {
            return score;
        }
    }
}
