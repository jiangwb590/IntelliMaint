package com.llmops.integration.scheduling;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 工单管理服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkOrderService {

    // 模拟工单存储
    private final Map<UUID, WorkOrder> workOrderStore = new ConcurrentHashMap<>();
    
    // 模拟任务存储
    private final Map<UUID, MaintenanceTask> taskStore = new ConcurrentHashMap<>();

    /**
     * 从维护任务创建工单
     */
    public WorkOrder createWorkOrder(MaintenanceTask task) {
        WorkOrder workOrder = WorkOrder.builder()
                .id(UUID.randomUUID())
                .orderNumber(WorkOrder.generateOrderNumber())
                .taskId(task.getId())
                .type(task.getType())
                .priority(task.getPriority())
                .status(WorkOrder.WorkOrderStatus.CREATED)
                .equipmentId(task.getEquipmentId())
                .equipmentCode(task.getEquipmentCode())
                .equipmentName(task.getEquipmentName())
                .equipmentLocation(task.getEquipmentLocation())
                .description(task.getDescription())
                .requiredParts(task.getRequiredParts())
                .faultCaseId(task.getFaultCaseId())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        
        workOrderStore.put(workOrder.getId(), workOrder);
        taskStore.put(task.getId(), task);
        
        log.info("[WorkOrderService] Created work order: {} for task: {}", 
                workOrder.getOrderNumber(), task.getCode());
        
        return workOrder;
    }

    /**
     * 指派工单
     */
    public WorkOrder assignWorkOrder(UUID workOrderId, UUID technicianId, String technicianName,
                                     LocalDateTime plannedStartTime, LocalDateTime plannedEndTime) {
        WorkOrder workOrder = workOrderStore.get(workOrderId);
        if (workOrder == null) {
            throw new IllegalArgumentException("工单不存在: " + workOrderId);
        }
        
        workOrder.setAssignedTechnicianId(technicianId);
        workOrder.setAssignedTechnicianName(technicianName);
        workOrder.setPlannedStartTime(plannedStartTime);
        workOrder.setPlannedEndTime(plannedEndTime);
        workOrder.setStatus(WorkOrder.WorkOrderStatus.ASSIGNED);
        workOrder.setUpdatedAt(LocalDateTime.now());
        
        log.info("[WorkOrderService] Assigned work order {} to technician {}", 
                workOrder.getOrderNumber(), technicianName);
        
        return workOrder;
    }

    /**
     * 开始工单
     */
    public WorkOrder startWorkOrder(UUID workOrderId) {
        WorkOrder workOrder = workOrderStore.get(workOrderId);
        if (workOrder == null) {
            throw new IllegalArgumentException("工单不存在: " + workOrderId);
        }
        
        workOrder.setActualStartTime(LocalDateTime.now());
        workOrder.setStatus(WorkOrder.WorkOrderStatus.IN_PROGRESS);
        workOrder.setUpdatedAt(LocalDateTime.now());
        
        log.info("[WorkOrderService] Started work order: {}", workOrder.getOrderNumber());
        
        return workOrder;
    }

    /**
     * 完成工单步骤
     */
    public WorkOrder completeStep(UUID workOrderId, int stepIndex, String notes, List<String> photos) {
        WorkOrder workOrder = workOrderStore.get(workOrderId);
        if (workOrder == null) {
            throw new IllegalArgumentException("工单不存在: " + workOrderId);
        }
        
        if (workOrder.getSteps() != null && stepIndex < workOrder.getSteps().size()) {
            WorkOrder.MaintenanceStep step = workOrder.getSteps().get(stepIndex);
            step.setCompleted(true);
            step.setCompletedAt(LocalDateTime.now());
            step.setNotes(notes);
            step.setPhotos(photos);
        }
        
        workOrder.setUpdatedAt(LocalDateTime.now());
        return workOrder;
    }

    /**
     * 完成工单
     */
    public WorkOrder completeWorkOrder(UUID workOrderId, WorkOrder.MaintenanceResult result) {
        WorkOrder workOrder = workOrderStore.get(workOrderId);
        if (workOrder == null) {
            throw new IllegalArgumentException("工单不存在: " + workOrderId);
        }
        
        workOrder.setActualEndTime(LocalDateTime.now());
        workOrder.setResult(result);
        workOrder.setStatus(WorkOrder.WorkOrderStatus.COMPLETED);
        workOrder.setCompletedAt(LocalDateTime.now());
        workOrder.setUpdatedAt(LocalDateTime.now());
        
        // 更新任务状态
        MaintenanceTask task = taskStore.get(workOrder.getTaskId());
        if (task != null) {
            task.setStatus(MaintenanceTask.TaskStatus.COMPLETED);
        }
        
        log.info("[WorkOrderService] Completed work order: {}, actual duration: {} minutes", 
                workOrder.getOrderNumber(), workOrder.getDurationMinutes());
        
        return workOrder;
    }

    /**
     * 获取工单
     */
    public WorkOrder getWorkOrder(UUID workOrderId) {
        return workOrderStore.get(workOrderId);
    }

    /**
     * 获取工单 by 编号
     */
    public WorkOrder getWorkOrderByNumber(String orderNumber) {
        return workOrderStore.values().stream()
                .filter(wo -> wo.getOrderNumber().equals(orderNumber))
                .findFirst()
                .orElse(null);
    }

    /**
     * 获取技术人员的工单列表
     */
    public List<WorkOrder> getWorkOrdersByTechnician(UUID technicianId) {
        return workOrderStore.values().stream()
                .filter(wo -> technicianId.equals(wo.getAssignedTechnicianId()))
                .sorted(Comparator.comparing(WorkOrder::getPlannedStartTime, 
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .collect(Collectors.toList());
    }

    /**
     * 获取设备的工单列表
     */
    public List<WorkOrder> getWorkOrdersByEquipment(UUID equipmentId) {
        return workOrderStore.values().stream()
                .filter(wo -> equipmentId.equals(wo.getEquipmentId()))
                .sorted(Comparator.comparing(WorkOrder::getCreatedAt).reversed())
                .collect(Collectors.toList());
    }

    /**
     * 获取待处理工单
     */
    public List<WorkOrder> getPendingWorkOrders() {
        return workOrderStore.values().stream()
                .filter(wo -> wo.getStatus() == WorkOrder.WorkOrderStatus.CREATED 
                        || wo.getStatus() == WorkOrder.WorkOrderStatus.ASSIGNED
                        || wo.getStatus() == WorkOrder.WorkOrderStatus.IN_PROGRESS)
                .sorted(Comparator.comparing(wo -> wo.getPriority().getScore(), Comparator.reverseOrder()))
                .collect(Collectors.toList());
    }

    /**
     * 获取超时工单
     */
    public List<WorkOrder> getOverdueWorkOrders() {
        LocalDateTime now = LocalDateTime.now();
        return workOrderStore.values().stream()
                .filter(wo -> wo.isOverdue(now))
                .sorted(Comparator.comparing(WorkOrder::getPlannedEndTime))
                .collect(Collectors.toList());
    }

    /**
     * 取消工单
     */
    public WorkOrder cancelWorkOrder(UUID workOrderId, String reason) {
        WorkOrder workOrder = workOrderStore.get(workOrderId);
        if (workOrder == null) {
            throw new IllegalArgumentException("工单不存在: " + workOrderId);
        }
        
        workOrder.setStatus(WorkOrder.WorkOrderStatus.CANCELLED);
        workOrder.setNotes(reason);
        workOrder.setUpdatedAt(LocalDateTime.now());
        
        // 更新任务状态
        MaintenanceTask task = taskStore.get(workOrder.getTaskId());
        if (task != null) {
            task.setStatus(MaintenanceTask.TaskStatus.CANCELLED);
        }
        
        log.info("[WorkOrderService] Cancelled work order: {}, reason: {}", 
                workOrder.getOrderNumber(), reason);
        
        return workOrder;
    }

    /**
     * 获取工单统计
     */
    public Map<String, Object> getWorkOrderStatistics() {
        Map<String, Object> stats = new HashMap<>();
        
        stats.put("total", workOrderStore.size());
        
        // 按状态统计
        Map<WorkOrder.WorkOrderStatus, Long> byStatus = workOrderStore.values().stream()
                .collect(Collectors.groupingBy(WorkOrder::getStatus, Collectors.counting()));
        stats.put("byStatus", byStatus);
        
        // 按优先级统计
        Map<MaintenanceTask.Priority, Long> byPriority = workOrderStore.values().stream()
                .collect(Collectors.groupingBy(WorkOrder::getPriority, Collectors.counting()));
        stats.put("byPriority", byPriority);
        
        // 今日完成数
        LocalDateTime todayStart = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0);
        long todayCompleted = workOrderStore.values().stream()
                .filter(wo -> wo.getCompletedAt() != null && wo.getCompletedAt().isAfter(todayStart))
                .count();
        stats.put("todayCompleted", todayCompleted);
        
        // 超时工单数
        stats.put("overdue", getOverdueWorkOrders().size());
        
        return stats;
    }

    /**
     * 初始化测试数据
     */
    public void initializeTestData() {
        if (!workOrderStore.isEmpty()) {
            return;
        }
        
        // 创建一些测试工单
        for (int i = 1; i <= 5; i++) {
            MaintenanceTask task = MaintenanceTask.builder()
                    .id(UUID.randomUUID())
                    .code("MT-" + String.format("%03d", i))
                    .name("维护任务-" + i)
                    .type(i % 2 == 0 ? MaintenanceTask.TaskType.PREVENTIVE : MaintenanceTask.TaskType.CORRECTIVE)
                    .priority(MaintenanceTask.Priority.values()[i % 4])
                    .equipmentId(UUID.randomUUID())
                    .equipmentCode("EQ-" + String.format("%03d", i))
                    .equipmentName("设备-" + i)
                    .equipmentLocation("车间-" + (i % 3 + 1) + "线")
                    .description("例行维护检查")
                    .estimatedDurationMinutes(60 + i * 15)
                    .status(MaintenanceTask.TaskStatus.PENDING)
                    .build();
            
            createWorkOrder(task);
        }
        
        log.info("[WorkOrderService] Initialized {} test work orders", workOrderStore.size());
    }
}
