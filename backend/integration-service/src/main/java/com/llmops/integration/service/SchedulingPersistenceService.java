package com.llmops.integration.service;

import com.llmops.integration.entity.*;
import com.llmops.integration.repository.*;
import com.llmops.integration.scheduling.*;
import com.llmops.integration.entity.WorkOrderEntity.WorkOrderStatus;
import com.llmops.integration.entity.TechnicianEntity.WorkStatus;
import com.llmops.integration.entity.MaintenanceTaskEntity.TaskStatus;
import com.llmops.integration.entity.MaintenanceTaskEntity.Priority;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 排程数据持久化服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SchedulingPersistenceService {

    private final MaintenanceTaskRepository taskRepository;
    private final TechnicianRepository technicianRepository;
    private final WorkOrderRepository workOrderRepository;
    private final MaintenanceScheduleRepository scheduleRepository;

    /**
     * 获取所有待排程任务
     */
    public List<MaintenanceTask> getPendingTasks(UUID workspaceId) {
        List<MaintenanceTaskEntity> entities;
        if (workspaceId != null) {
            entities = taskRepository.findByWorkspaceIdAndStatusIn(workspaceId, 
                    Arrays.asList(TaskStatus.PENDING));
        } else {
            entities = taskRepository.findByStatus(TaskStatus.PENDING);
        }
        return entities.stream()
                .map(this::toTaskModel)
                .collect(Collectors.toList());
    }

    /**
     * 获取所有技术人员
     */
    public List<Technician> getAllTechnicians(UUID workspaceId) {
        List<TechnicianEntity> entities;
        if (workspaceId != null) {
            entities = technicianRepository.findByWorkspaceId(workspaceId);
        } else {
            entities = technicianRepository.findAll();
        }
        return entities.stream()
                .map(this::toTechnicianModel)
                .collect(Collectors.toList());
    }

    /**
     * 获取最新排程结果
     */
    public Optional<MaintenanceSchedule> getLatestSchedule(UUID workspaceId) {
        Optional<MaintenanceScheduleEntity> entity;
        if (workspaceId != null) {
            entity = scheduleRepository.findFirstByWorkspaceIdOrderByCreatedAtDesc(workspaceId);
        } else {
            entity = scheduleRepository.findFirstByOrderByCreatedAtDesc();
        }
        return entity.map(this::toScheduleModel);
    }

    /**
     * 获取所有工单
     */
    public List<WorkOrder> getAllWorkOrders(UUID workspaceId) {
        List<WorkOrderEntity> entities;
        if (workspaceId != null) {
            entities = workOrderRepository.findByWorkspaceId(workspaceId);
        } else {
            entities = workOrderRepository.findAll();
        }
        return entities.stream()
                .map(this::toWorkOrderModel)
                .collect(Collectors.toList());
    }

    /**
     * 执行智能排程并持久化（事务操作）
     */
    @Transactional
    public MaintenanceSchedule executeAndPersistSchedule(
            List<MaintenanceTask> tasks,
            List<Technician> technicians,
            MaintenanceSchedule.SchedulingParameters parameters,
            UUID workspaceId) {

        log.info("[SchedulingPersistenceService] Starting scheduling with {} tasks, {} technicians", 
                tasks.size(), technicians.size());

        LocalDateTime now = LocalDateTime.now();

        // 1. 执行排程算法
        SchedulingService schedulingService = new SchedulingService();
        MaintenanceSchedule schedule = schedulingService.schedule(tasks, technicians, parameters);

        // 2. 保存排程结果（不设置ID，让JPA自动生成新ID）
        MaintenanceScheduleEntity scheduleEntity = toScheduleEntity(schedule, workspaceId);
        scheduleEntity.setId(null); // 确保是新建记录
        scheduleEntity = scheduleRepository.save(scheduleEntity);

        // 3. 更新任务状态为已排程
        Set<UUID> scheduledTaskIds = schedule.getItems().stream()
                .map(MaintenanceSchedule.ScheduleItem::getTaskId)
                .collect(Collectors.toSet());

        for (UUID taskId : scheduledTaskIds) {
            taskRepository.findById(taskId).ifPresent(task -> {
                task.setStatus(TaskStatus.SCHEDULED);
                task.setUpdatedAt(now);
                taskRepository.save(task);
            });
        }

        // 4. 更新技术人员状态为忙碌
        Set<UUID> assignedTechnicianIds = schedule.getItems().stream()
                .map(MaintenanceSchedule.ScheduleItem::getTechnicianId)
                .collect(Collectors.toSet());

        for (UUID techId : assignedTechnicianIds) {
            technicianRepository.findById(techId).ifPresent(tech -> {
                tech.setStatus(WorkStatus.BUSY);
                tech.setUpdatedAt(now);
                technicianRepository.save(tech);
            });
        }

        // 5. 创建工单并指派
        for (MaintenanceSchedule.ScheduleItem item : schedule.getItems()) {
            MaintenanceTask task = tasks.stream()
                    .filter(t -> t.getId().equals(item.getTaskId()))
                    .findFirst()
                    .orElse(null);

            if (task != null) {
                WorkOrderEntity wo = WorkOrderEntity.builder()
                        .taskId(task.getId())
                        .type(task.getType())
                        .priority(task.getPriority())
                        .status(WorkOrderStatus.ASSIGNED)
                        .equipmentId(task.getEquipmentId())
                        .equipmentCode(task.getEquipmentCode())
                        .equipmentName(task.getEquipmentName())
                        .equipmentLocation(task.getEquipmentLocation())
                        .description(task.getDescription())
                        .assignedTechnicianId(item.getTechnicianId())
                        .assignedTechnicianName(item.getTechnicianName())
                        .plannedStartTime(item.getPlannedStartTime())
                        .plannedEndTime(item.getPlannedEndTime())
                        .faultCaseId(task.getFaultCaseId())
                        .workspaceId(workspaceId)
                        .build();
                workOrderRepository.save(wo);
            }
        }

        log.info("[SchedulingPersistenceService] Schedule completed: {} tasks scheduled, {} work orders created",
                schedule.getItems().size(), schedule.getItems().size());

        return toScheduleModel(scheduleEntity);
    }

    /**
     * 创建维护任务
     */
    @Transactional
    public MaintenanceTask createTask(MaintenanceTask task, UUID workspaceId) {
        MaintenanceTaskEntity entity = toTaskEntity(task, workspaceId);
        entity.setId(null); // 确保是新建记录，让 JPA 自动生成 ID
        entity = taskRepository.save(entity);
        return toTaskModel(entity);
    }

    /**
     * 创建技术人员
     */
    @Transactional
    public Technician createTechnician(Technician technician, UUID workspaceId) {
        TechnicianEntity entity = toTechnicianEntity(technician, workspaceId);
        entity.setId(null); // 确保是新建记录
        entity = technicianRepository.save(entity);
        return toTechnicianModel(entity);
    }

    /**
     * 获取工单统计
     */
    public Map<String, Object> getStatistics(UUID workspaceId) {
        Map<String, Object> stats = new HashMap<>();

        long total = workspaceId != null 
                ? workOrderRepository.countByWorkspaceIdAndStatus(workspaceId, null)
                : workOrderRepository.count();

        // 按状态统计
        Map<WorkOrderStatus, Long> byStatus = new HashMap<>();
        for (WorkOrderStatus status : WorkOrderStatus.values()) {
            long count = workspaceId != null
                    ? workOrderRepository.countByWorkspaceIdAndStatus(workspaceId, status)
                    : workOrderRepository.countByStatus(status);
            if (count > 0) {
                byStatus.put(status, count);
            }
        }

        // 今日完成数
        LocalDateTime todayStart = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0);
        long todayCompleted = workOrderRepository.findByStatus(WorkOrderStatus.COMPLETED).stream()
                .filter(wo -> wo.getCompletedAt() != null && wo.getCompletedAt().isAfter(todayStart))
                .count();

        // 待排程任务数
        long pendingTasks = workspaceId != null
                ? taskRepository.findByWorkspaceIdAndStatusIn(workspaceId, Arrays.asList(TaskStatus.PENDING)).size()
                : taskRepository.countByStatus(TaskStatus.PENDING);

        stats.put("total", total);
        stats.put("byStatus", byStatus);
        stats.put("todayCompleted", todayCompleted);
        stats.put("pendingTasks", pendingTasks);
        stats.put("availableTechnicians", 
                workspaceId != null 
                        ? technicianRepository.findByWorkspaceId(workspaceId).stream()
                                .filter(t -> t.getStatus() == WorkStatus.AVAILABLE).count()
                        : technicianRepository.countByStatus(WorkStatus.AVAILABLE));

        return stats;
    }

    // ==================== 转换方法 ====================

    private MaintenanceTask toTaskModel(MaintenanceTaskEntity e) {
        // 处理可能为null的枚举类型
        com.llmops.integration.scheduling.MaintenanceTask.TaskType taskType = 
            e.getType() != null ? com.llmops.integration.scheduling.MaintenanceTask.TaskType.valueOf(e.getType().name()) 
            : com.llmops.integration.scheduling.MaintenanceTask.TaskType.CORRECTIVE;
        
        com.llmops.integration.scheduling.MaintenanceTask.Priority priority = 
            e.getPriority() != null ? com.llmops.integration.scheduling.MaintenanceTask.Priority.valueOf(e.getPriority().name()) 
            : com.llmops.integration.scheduling.MaintenanceTask.Priority.MEDIUM;
        
        com.llmops.integration.scheduling.MaintenanceTask.TaskStatus status = 
            e.getStatus() != null ? com.llmops.integration.scheduling.MaintenanceTask.TaskStatus.valueOf(e.getStatus().name()) 
            : com.llmops.integration.scheduling.MaintenanceTask.TaskStatus.PENDING;
        
        return MaintenanceTask.builder()
                .id(e.getId())
                .code(e.getCode())
                .name(e.getName())
                .type(taskType)
                .priority(priority)
                .equipmentId(e.getEquipmentId())
                .equipmentCode(e.getEquipmentCode())
                .equipmentName(e.getEquipmentName())
                .equipmentLocation(e.getEquipmentLocation())
                .description(e.getDescription())
                .estimatedDurationMinutes(e.getEstimatedDurationMinutes())
                .earliestStartTime(e.getEarliestStartTime())
                .latestEndTime(e.getLatestEndTime())
                .healthThreshold(e.getHealthThreshold() != null ? e.getHealthThreshold() : 0.0)
                .currentHealthScore(e.getCurrentHealthScore() != null ? e.getCurrentHealthScore() : 0.0)
                .status(status)
                .faultCaseId(e.getFaultCaseId())
                .urgencyScore(e.getUrgencyScore() != null ? e.getUrgencyScore() : 0.0)
                .createdAt(e.getCreatedAt())
                .build();
    }

    private MaintenanceTaskEntity toTaskEntity(MaintenanceTask m, UUID workspaceId) {
        return MaintenanceTaskEntity.builder()
                .id(m.getId())
                .code(m.getCode())
                .name(m.getName())
                .type(MaintenanceTaskEntity.TaskType.valueOf(m.getType().name()))
                .priority(MaintenanceTaskEntity.Priority.valueOf(m.getPriority().name()))
                .equipmentId(m.getEquipmentId())
                .equipmentCode(m.getEquipmentCode())
                .equipmentName(m.getEquipmentName())
                .equipmentLocation(m.getEquipmentLocation())
                .description(m.getDescription())
                .estimatedDurationMinutes(m.getEstimatedDurationMinutes())
                .earliestStartTime(m.getEarliestStartTime())
                .latestEndTime(m.getLatestEndTime())
                .healthThreshold(m.getHealthThreshold())
                .currentHealthScore(m.getCurrentHealthScore())
                .status(MaintenanceTaskEntity.TaskStatus.valueOf(m.getStatus().name()))
                .faultCaseId(m.getFaultCaseId())
                .urgencyScore(m.getUrgencyScore())
                .workspaceId(workspaceId)
                .build();
    }

    private Technician toTechnicianModel(TechnicianEntity e) {
        List<Technician.Skill> skills = null;
        if (e.getSkills() != null) {
            skills = e.getSkills().stream()
                    .map(s -> Technician.Skill.builder()
                            .name(s.getName())
                            .level(Technician.Skill.SkillLevel.valueOf(s.getLevel()))
                            .certificationExpiry(s.getCertificationExpiry())
                            .build())
                    .collect(Collectors.toList());
        }

        return Technician.builder()
                .id(e.getId())
                .employeeCode(e.getEmployeeCode())
                .name(e.getName())
                .team(e.getTeam())
                .status(Technician.WorkStatus.valueOf(e.getStatus().name()))
                .currentLocation(e.getCurrentLocation())
                .currentTaskId(e.getCurrentTaskId())
                .phone(e.getPhone())
                .todayWorkedMinutes(e.getTodayWorkedMinutes())
                .maxDailyWorkMinutes(e.getMaxDailyWorkMinutes())
                .efficiencyFactor(e.getEfficiencyFactor())
                .skills(skills)
                .build();
    }

    private TechnicianEntity toTechnicianEntity(Technician m, UUID workspaceId) {
        List<TechnicianEntity.SkillJson> skills = null;
        if (m.getSkills() != null) {
            skills = m.getSkills().stream()
                    .map(s -> TechnicianEntity.SkillJson.builder()
                            .name(s.getName())
                            .level(s.getLevel().name())
                            .certificationExpiry(s.getCertificationExpiry())
                            .build())
                    .collect(Collectors.toList());
        }

        return TechnicianEntity.builder()
                .id(m.getId())
                .employeeCode(m.getEmployeeCode())
                .name(m.getName())
                .team(m.getTeam())
                .status(TechnicianEntity.WorkStatus.valueOf(m.getStatus().name()))
                .currentLocation(m.getCurrentLocation())
                .currentTaskId(m.getCurrentTaskId())
                .phone(m.getPhone())
                .todayWorkedMinutes(m.getTodayWorkedMinutes())
                .maxDailyWorkMinutes(m.getMaxDailyWorkMinutes())
                .efficiencyFactor(m.getEfficiencyFactor())
                .skills(skills)
                .workspaceId(workspaceId)
                .build();
    }

    private WorkOrder toWorkOrderModel(WorkOrderEntity e) {
        // 处理可能为null的枚举类型
        com.llmops.integration.scheduling.MaintenanceTask.TaskType workOrderType = 
            e.getType() != null ? com.llmops.integration.scheduling.MaintenanceTask.TaskType.valueOf(e.getType().name()) 
            : com.llmops.integration.scheduling.MaintenanceTask.TaskType.CORRECTIVE;
        
        com.llmops.integration.scheduling.MaintenanceTask.Priority priority = 
            e.getPriority() != null ? com.llmops.integration.scheduling.MaintenanceTask.Priority.valueOf(e.getPriority().name()) 
            : com.llmops.integration.scheduling.MaintenanceTask.Priority.MEDIUM;
        
        com.llmops.integration.scheduling.WorkOrder.WorkOrderStatus status = 
            e.getStatus() != null ? com.llmops.integration.scheduling.WorkOrder.WorkOrderStatus.valueOf(e.getStatus().name()) 
            : com.llmops.integration.scheduling.WorkOrder.WorkOrderStatus.CREATED;
        
        return WorkOrder.builder()
                .id(e.getId())
                .orderNumber(e.getOrderNumber())
                .taskId(e.getTaskId())
                .type(workOrderType)
                .priority(priority)
                .status(status)
                .equipmentId(e.getEquipmentId())
                .equipmentCode(e.getEquipmentCode())
                .equipmentName(e.getEquipmentName())
                .equipmentLocation(e.getEquipmentLocation())
                .description(e.getDescription())
                .assignedTechnicianId(e.getAssignedTechnicianId())
                .assignedTechnicianName(e.getAssignedTechnicianName())
                .plannedStartTime(e.getPlannedStartTime())
                .plannedEndTime(e.getPlannedEndTime())
                .actualStartTime(e.getActualStartTime())
                .actualEndTime(e.getActualEndTime())
                .faultCaseId(e.getFaultCaseId())
                .notes(e.getNotes())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .completedAt(e.getCompletedAt())
                .build();
    }

    private MaintenanceSchedule toScheduleModel(MaintenanceScheduleEntity e) {
        List<MaintenanceSchedule.ScheduleItem> items = null;
        if (e.getItems() != null) {
            items = e.getItems().stream()
                    .map(i -> MaintenanceSchedule.ScheduleItem.builder()
                            .taskId(UUID.fromString(i.getTaskId()))
                            .taskCode(i.getTaskCode())
                            .taskName(i.getTaskName())
                            .priority(com.llmops.integration.scheduling.MaintenanceTask.Priority.valueOf(i.getPriority()))
                            .technicianId(UUID.fromString(i.getTechnicianId()))
                            .technicianName(i.getTechnicianName())
                            .plannedStartTime(i.getPlannedStartTime())
                            .plannedEndTime(i.getPlannedEndTime())
                            .location(i.getLocation())
                            .requiredParts(i.getRequiredParts())
                            .urgencyScore(i.getUrgencyScore())
                            .notes(i.getNotes())
                            .build())
                    .collect(Collectors.toList());
        }

        return MaintenanceSchedule.builder()
                .id(e.getId())
                .name(e.getName())
                .scheduleDate(e.getScheduleDate())
                .startTime(e.getStartTime())
                .endTime(e.getEndTime())
                .status(MaintenanceSchedule.ScheduleStatus.valueOf(e.getStatus().name()))
                .items(items != null ? items : new ArrayList<>())
                .statistics(e.getStatistics() != null ? MaintenanceSchedule.ScheduleStatistics.builder()
                        .totalTasks(e.getStatistics().getTotalTasks())
                        .scheduledTasks(e.getStatistics().getScheduledTasks())
                        .unscheduledTasks(e.getStatistics().getUnscheduledTasks())
                        .totalTechnicians(e.getStatistics().getTotalTechnicians())
                        .activeTechnicians(e.getStatistics().getActiveTechnicians())
                        .totalWorkMinutes(e.getStatistics().getTotalWorkMinutes())
                        .averageUtilization(e.getStatistics().getAverageUtilization())
                        .criticalTasksScheduled(e.getStatistics().getCriticalTasksScheduled())
                        .highPriorityTasksScheduled(e.getStatistics().getHighPriorityTasksScheduled())
                        .build() : null)
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private MaintenanceScheduleEntity toScheduleEntity(MaintenanceSchedule m, UUID workspaceId) {
        List<MaintenanceScheduleEntity.ScheduleItemJson> items = null;
        if (m.getItems() != null) {
            items = m.getItems().stream()
                    .map(i -> MaintenanceScheduleEntity.ScheduleItemJson.builder()
                            .taskId(i.getTaskId().toString())
                            .taskCode(i.getTaskCode())
                            .taskName(i.getTaskName())
                            .priority(i.getPriority().name())
                            .technicianId(i.getTechnicianId().toString())
                            .technicianName(i.getTechnicianName())
                            .plannedStartTime(i.getPlannedStartTime())
                            .plannedEndTime(i.getPlannedEndTime())
                            .location(i.getLocation())
                            .requiredParts(i.getRequiredParts())
                            .urgencyScore(i.getUrgencyScore())
                            .notes(i.getNotes())
                            .build())
                    .collect(Collectors.toList());
        }

        MaintenanceScheduleEntity.StatisticsJson stats = null;
        if (m.getStatistics() != null) {
            stats = MaintenanceScheduleEntity.StatisticsJson.builder()
                    .totalTasks(m.getStatistics().getTotalTasks())
                    .scheduledTasks(m.getStatistics().getScheduledTasks())
                    .unscheduledTasks(m.getStatistics().getUnscheduledTasks())
                    .totalTechnicians(m.getStatistics().getTotalTechnicians())
                    .activeTechnicians(m.getStatistics().getActiveTechnicians())
                    .totalWorkMinutes(m.getStatistics().getTotalWorkMinutes())
                    .averageUtilization(m.getStatistics().getAverageUtilization())
                    .criticalTasksScheduled(m.getStatistics().getCriticalTasksScheduled())
                    .highPriorityTasksScheduled(m.getStatistics().getHighPriorityTasksScheduled())
                    .build();
        }

        return MaintenanceScheduleEntity.builder()
                .id(m.getId())
                .name(m.getName())
                .scheduleDate(m.getScheduleDate())
                .startTime(m.getStartTime())
                .endTime(m.getEndTime())
                .status(MaintenanceScheduleEntity.ScheduleStatus.valueOf(m.getStatus().name()))
                .items(items)
                .statistics(stats)
                .workspaceId(workspaceId)
                .build();
    }
}
