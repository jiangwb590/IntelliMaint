package com.llmops.integration.controller;

import com.llmops.common.result.Result;
import com.llmops.integration.dto.SignatureDTO;
import com.llmops.integration.entity.*;
import com.llmops.integration.repository.*;
import com.llmops.integration.scheduling.*;
import com.llmops.integration.service.FaultCaseDispatchService;
import com.llmops.integration.service.PartReservationService;
import com.llmops.integration.service.SchedulingPersistenceService;
import com.llmops.integration.service.WorkOrderLifecycleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 智能排程 API
 */
@Slf4j
@RestController
@RequestMapping("/scheduling")
@RequiredArgsConstructor
@Tag(name = "Scheduling API", description = "智能排程接口")
public class SchedulingController {

    private final SchedulingPersistenceService persistenceService;
    private final MaintenanceTaskRepository taskRepository;
    private final TechnicianRepository technicianRepository;
    private final WorkOrderRepository workOrderRepository;
    private final FaultCaseDispatchService dispatchService;
    private final com.llmops.integration.service.AIDispatchRecommendationService aiRecommendationService;
    private final WorkOrderLifecycleService lifecycleService;
    private final PartReservationService partReservationService;

    // 默认工作空间ID（用于测试）
    private static final UUID DEFAULT_WORKSPACE = UUID.fromString("4425f619-0708-4616-8a3a-5a60eaf708f3");

    /**
     * 本地异常处理 - 捕获并显示详细错误
     */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e) {
        log.error("SchedulingController异常: ", e);
        return Result.error(500, "错误: " + e.getClass().getSimpleName() + " - " + e.getMessage());
    }

    // ==================== 任务接口 ====================

    /**
     * 获取待排程任务列表
     */
    @GetMapping("/tasks")
    @Operation(summary = "获取待排程任务列表")
    public Result<List<MaintenanceTask>> getPendingTasks() {
        List<MaintenanceTask> tasks = persistenceService.getPendingTasks(DEFAULT_WORKSPACE);
        return Result.success(tasks);
    }

    /**
     * 创建维护任务
     */
    @PostMapping("/tasks")
    @Operation(summary = "创建维护任务")
    public Result<MaintenanceTask> createTask(@RequestBody MaintenanceTask task) {
        MaintenanceTask created = persistenceService.createTask(task, DEFAULT_WORKSPACE);
        return Result.success(created);
    }

    /**
     * 从故障案例创建维护任务
     */
    @PostMapping("/tasks/from-fault-case")
    @Operation(summary = "从故障案例创建维护任务", description = "根据故障案例信息创建待排程的维护任务")
    public Result<MaintenanceTask> createTaskFromFaultCase(@RequestBody Map<String, Object> data) {
        log.info("[SchedulingController] Creating task from fault case: {}", data);
        
        String faultCaseIdStr = (String) data.get("faultCaseId");
        String title = (String) data.get("title");
        String description = (String) data.get("description");
        String riskLevel = (String) data.get("riskLevel");
        String equipmentIdStr = (String) data.get("equipmentId");
        String equipmentCode = (String) data.get("equipmentCode");
        String equipmentName = (String) data.get("equipmentName");
        String equipmentLocation = (String) data.get("equipmentLocation");

        // 解析 UUID
        UUID faultCaseId = null;
        UUID equipmentId = null;
        try {
            if (faultCaseIdStr != null && !faultCaseIdStr.isEmpty()) {
                faultCaseId = UUID.fromString(faultCaseIdStr);
            }
            if (equipmentIdStr != null && !equipmentIdStr.isEmpty()) {
                equipmentId = UUID.fromString(equipmentIdStr);
            }
        } catch (IllegalArgumentException e) {
            log.error("[SchedulingController] Invalid UUID format: {}", e.getMessage());
            return Result.error(400, "无效的ID格式");
        }

        // 确定优先级
        MaintenanceTask.Priority priority = MaintenanceTask.Priority.MEDIUM;
        if ("HIGH".equals(riskLevel) || "CRITICAL".equals(riskLevel)) {
            priority = MaintenanceTask.Priority.HIGH;
        } else if ("LOW".equals(riskLevel)) {
            priority = MaintenanceTask.Priority.LOW;
        }

        // 生成任务编码
        String taskCode = "MT" + LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS"));

        // 创建维护任务
        try {
            MaintenanceTask task = MaintenanceTask.builder()
                    .code(taskCode)
                    .name(title != null ? title : "故障维护任务")
                    .type(MaintenanceTask.TaskType.CORRECTIVE)
                    .priority(priority)
                    .equipmentId(equipmentId)
                    .equipmentCode(equipmentCode)
                    .equipmentName(equipmentName)
                    .equipmentLocation(equipmentLocation)
                    .description(description)
                    .estimatedDurationMinutes(60)
                    .earliestStartTime(LocalDateTime.now())
                    .latestEndTime(LocalDateTime.now().plusHours(8))
                    .healthThreshold(0.0)
                    .currentHealthScore(0.0)
                    .status(MaintenanceTask.TaskStatus.PENDING)
                    .faultCaseId(faultCaseId)
                    .createdAt(LocalDateTime.now())
                    .build();

            MaintenanceTask created = persistenceService.createTask(task, DEFAULT_WORKSPACE);
            log.info("[SchedulingController] Created task from fault case: {}, code: {}", 
                    created.getId(), created.getCode());

            return Result.success(created);
        } catch (Exception e) {
            log.error("[SchedulingController] Failed to create task: {}", e.getMessage(), e);
            return Result.error(500, "创建任务失败: " + e.getMessage());
        }
    }

    // ==================== 技术人员接口 ====================

    /**
     * 获取技术人员列表
     */
    @GetMapping("/technicians")
    @Operation(summary = "获取技术人员列表")
    public Result<List<Technician>> getTechnicians() {
        List<Technician> technicians = persistenceService.getAllTechnicians(DEFAULT_WORKSPACE);
        return Result.success(technicians);
    }

    /**
     * 创建技术人员
     */
    @PostMapping("/technicians")
    @Operation(summary = "创建技术人员")
    public Result<Technician> createTechnician(@RequestBody Technician technician) {
        Technician created = persistenceService.createTechnician(technician, DEFAULT_WORKSPACE);
        return Result.success(created);
    }

    /**
     * 更新技术人员状态
     */
    @PutMapping("/technicians/{id}/status")
    @Operation(summary = "更新技术人员状态")
    public Result<Technician> updateTechnicianStatus(
            @PathVariable UUID id,
            @RequestBody Map<String, String> request) {
        String statusStr = request.get("status");
        if (statusStr == null) {
            return Result.error(400, "状态不能为空");
        }
        
        Optional<TechnicianEntity> entityOpt = technicianRepository.findById(id);
        if (entityOpt.isEmpty()) {
            return Result.error(404, "技术人员不存在");
        }
        
        TechnicianEntity entity = entityOpt.get();
        try {
            TechnicianEntity.WorkStatus status = TechnicianEntity.WorkStatus.valueOf(statusStr);
            entity.setStatus(status);
            entity.setUpdatedAt(LocalDateTime.now());
            technicianRepository.save(entity);
            
            return Result.success(Technician.builder()
                    .id(entity.getId())
                    .name(entity.getName())
                    .status(Technician.WorkStatus.valueOf(entity.getStatus().name()))
                    .build());
        } catch (IllegalArgumentException e) {
            return Result.error(400, "无效的状态值: " + statusStr);
        }
    }

    // ==================== 排程接口 ====================

    /**
     * 执行智能排程
     */
    @PostMapping("/execute")
    @Operation(summary = "执行智能排程", description = "对给定任务列表执行智能排程并持久化")
    public Result<MaintenanceSchedule> executeScheduling(
            @RequestBody SchedulingRequest request) {
        
        log.info("[SchedulingController] Executing scheduling for {} tasks with {} technicians", 
                request.getTasks().size(), request.getTechnicians().size());
        
        MaintenanceSchedule schedule = persistenceService.executeAndPersistSchedule(
                request.getTasks(),
                request.getTechnicians(),
                request.getParameters() != null ? request.getParameters() : getDefaultParameters(),
                DEFAULT_WORKSPACE
        );
        
        return Result.success(schedule);
    }

    /**
     * 获取最新的排程结果
     */
    @GetMapping("/latest")
    @Operation(summary = "获取最新排程结果", description = "获取最近一次执行的排程结果")
    public Result<MaintenanceSchedule> getLatestSchedule() {
        Optional<MaintenanceSchedule> schedule = persistenceService.getLatestSchedule(DEFAULT_WORKSPACE);
        return Result.success(schedule.orElse(null));
    }

    /**
     * 获取已排程的任务ID列表
     */
    @GetMapping("/scheduled-task-ids")
    @Operation(summary = "获取已排程任务ID", description = "获取已经被排程的任务ID列表")
    public Result<Set<UUID>> getScheduledTaskIds() {
        Set<UUID> taskIds = new HashSet<>();
        persistenceService.getLatestSchedule(DEFAULT_WORKSPACE).ifPresent(schedule -> {
            if (schedule.getItems() != null) {
                schedule.getItems().forEach(item -> taskIds.add(item.getTaskId()));
            }
        });
        return Result.success(taskIds);
    }

    // ==================== 工单接口 ====================

    /**
     * 获取工单列表
     */
    @GetMapping("/work-orders")
    @Operation(summary = "获取工单列表", description = "获取工单列表，可按状态筛选")
    public Result<List<WorkOrder>> getWorkOrders(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) UUID technicianId,
            @RequestParam(required = false) UUID equipmentId) {
        
        List<WorkOrder> workOrders = persistenceService.getAllWorkOrders(DEFAULT_WORKSPACE);
        return Result.success(workOrders);
    }

    /**
     * 获取工单详情
     */
    @GetMapping("/work-orders/{workOrderId}")
    @Operation(summary = "获取工单详情")
    public Result<WorkOrder> getWorkOrder(@PathVariable UUID workOrderId) {
        Optional<WorkOrderEntity> entity = workOrderRepository.findById(workOrderId);
        if (entity.isEmpty()) {
            return Result.error(404, "工单不存在");
        }
        
        WorkOrderEntity e = entity.get();
        WorkOrder wo = WorkOrder.builder()
                .id(e.getId())
                .orderNumber(e.getOrderNumber())
                .taskId(e.getTaskId())
                .type(MaintenanceTask.TaskType.valueOf(e.getType().name()))
                .priority(MaintenanceTask.Priority.valueOf(e.getPriority().name()))
                .status(WorkOrder.WorkOrderStatus.valueOf(e.getStatus().name()))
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
        
        return Result.success(wo);
    }

    /**
     * 指派工单
     */
    @PutMapping("/work-orders/{workOrderId}/assign")
    @Operation(summary = "指派工单", description = "将工单指派给技术人员")
    public Result<WorkOrder> assignWorkOrder(
            @PathVariable UUID workOrderId,
            @RequestBody AssignRequest request) {
        
        Optional<WorkOrderEntity> entityOpt = workOrderRepository.findById(workOrderId);
        if (entityOpt.isEmpty()) {
            return Result.error(404, "工单不存在");
        }
        
        WorkOrderEntity entity = entityOpt.get();
        entity.setAssignedTechnicianId(request.getTechnicianId());
        entity.setAssignedTechnicianName(request.getTechnicianName());
        entity.setPlannedStartTime(request.getPlannedStartTime());
        entity.setPlannedEndTime(request.getPlannedEndTime());
        entity.setStatus(WorkOrderEntity.WorkOrderStatus.ASSIGNED);
        entity.setUpdatedAt(LocalDateTime.now());
        
        workOrderRepository.save(entity);
        
        return Result.success(WorkOrder.builder()
                .id(entity.getId())
                .orderNumber(entity.getOrderNumber())
                .status(WorkOrder.WorkOrderStatus.valueOf(entity.getStatus().name()))
                .assignedTechnicianId(entity.getAssignedTechnicianId())
                .assignedTechnicianName(entity.getAssignedTechnicianName())
                .plannedStartTime(entity.getPlannedStartTime())
                .plannedEndTime(entity.getPlannedEndTime())
                .build());
    }

    /**
     * 开始工单（ACCEPTED → IN_PROGRESS）
     */
    @PutMapping("/work-orders/{workOrderId}/start")
    @Operation(summary = "开始工单", description = "开始执行工单，采集修前设备快照")
    public Result<WorkOrder> startWorkOrder(@PathVariable UUID workOrderId) {
        Optional<WorkOrderEntity> entityOpt = workOrderRepository.findById(workOrderId);
        if (entityOpt.isEmpty()) {
            return Result.error(404, "工单不存在");
        }

        WorkOrderEntity entity = entityOpt.get();
        // 状态校验：仅 ACCEPTED 状态可开始
        if (entity.getStatus() != WorkOrderEntity.WorkOrderStatus.ACCEPTED
                && entity.getStatus() != WorkOrderEntity.WorkOrderStatus.ASSIGNED) {
            return Result.error(400, "工单状态为" + entity.getStatus() + "，无法开始");
        }
        entity.setActualStartTime(LocalDateTime.now());
        entity.setStatus(WorkOrderEntity.WorkOrderStatus.IN_PROGRESS);
        entity.setUpdatedAt(LocalDateTime.now());

        workOrderRepository.save(entity);

        // 异步采集修前快照（不阻塞主流程）
        try {
            lifecycleService.capturePreRepairSnapshot(workOrderId);
        } catch (Exception e) {
            log.warn("[SchedulingController] 修前快照采集失败，不影响工单启动: {}", e.getMessage());
        }

        return Result.success(WorkOrder.builder()
                .id(entity.getId())
                .status(WorkOrder.WorkOrderStatus.IN_PROGRESS)
                .actualStartTime(entity.getActualStartTime())
                .build());
    }

    /**
     * 完成工单
     */
    @PutMapping("/work-orders/{workOrderId}/complete")
    @Operation(summary = "完成工单", description = "完成工单并填写结果")
    public Result<WorkOrder> completeWorkOrder(
            @PathVariable UUID workOrderId,
            @RequestBody WorkOrder.MaintenanceResult result) {
        
        Optional<WorkOrderEntity> entityOpt = workOrderRepository.findById(workOrderId);
        if (entityOpt.isEmpty()) {
            return Result.error(404, "工单不存在");
        }
        
        WorkOrderEntity entity = entityOpt.get();
        entity.setActualEndTime(LocalDateTime.now());
        entity.setStatus(WorkOrderEntity.WorkOrderStatus.COMPLETED);
        entity.setCompletedAt(LocalDateTime.now());
        entity.setUpdatedAt(LocalDateTime.now());
        
        // 保存结果
        WorkOrderEntity.ResultJson resultJson = WorkOrderEntity.ResultJson.builder()
                .successful(result.isSuccessful())
                .rootCause(result.getRootCause())
                .solution(result.getSolution())
                .recommendations(result.getRecommendations())
                .actualDurationMinutes(result.getActualDurationMinutes())
                .laborCost(result.getLaborCost())
                .partsCost(result.getPartsCost())
                .totalCost(result.getTotalCost())
                .technicianSignature(result.getTechnicianSignature())
                .supervisorSignature(result.getSupervisorSignature())
                .build();
        entity.setResult(resultJson);
        
        workOrderRepository.save(entity);
        
        // 更新关联的维护任务状态
        if (entity.getTaskId() != null) {
            taskRepository.findById(entity.getTaskId()).ifPresent(task -> {
                task.setStatus(MaintenanceTaskEntity.TaskStatus.COMPLETED);
                task.setUpdatedAt(LocalDateTime.now());
                taskRepository.save(task);
            });
        }
        
        // 调用一键派工服务更新故障案例状态和技术人员状态
        try {
            UUID workspaceId = entity.getWorkspaceId() != null ? entity.getWorkspaceId() : DEFAULT_WORKSPACE;
            dispatchService.onWorkOrderCompleted(workspaceId, workOrderId, "system");
        } catch (Exception e) {
            log.warn("[SchedulingController] Failed to update fault case status: {}", e.getMessage());
        }
        
        return Result.success(WorkOrder.builder()
                .id(entity.getId())
                .status(WorkOrder.WorkOrderStatus.COMPLETED)
                .actualEndTime(entity.getActualEndTime())
                .completedAt(entity.getCompletedAt())
                .build());
    }

    /**
     * 获取工单统计
     */
    @GetMapping("/work-orders/statistics")
    @Operation(summary = "获取工单统计")
    public Result<Map<String, Object>> getWorkOrderStatistics() {
        Map<String, Object> stats = persistenceService.getStatistics(DEFAULT_WORKSPACE);
        return Result.success(stats);
    }

    /**
     * 从故障案例创建工单
     */
    @PostMapping("/work-orders/from-fault-case")
    @Operation(summary = "从故障案例创建工单", description = "根据故障案例信息创建维护工单")
    public Result<WorkOrder> createWorkOrderFromFaultCase(@RequestBody Map<String, Object> data) {
        log.info("[SchedulingController] Creating work order from fault case: {}", data);
        
        String faultCaseIdStr = (String) data.get("faultCaseId");
        String title = (String) data.get("title");
        String description = (String) data.get("description");
        String riskLevel = (String) data.get("riskLevel");
        String equipmentIdStr = (String) data.get("equipmentId");

        // 生成唯一工单编号
        String orderNumber = "WO" + LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS"));

        // 确定优先级
        com.llmops.integration.scheduling.MaintenanceTask.Priority priority = 
            com.llmops.integration.scheduling.MaintenanceTask.Priority.MEDIUM;
        if ("HIGH".equals(riskLevel) || "CRITICAL".equals(riskLevel)) {
            priority = com.llmops.integration.scheduling.MaintenanceTask.Priority.HIGH;
        } else if ("LOW".equals(riskLevel)) {
            priority = com.llmops.integration.scheduling.MaintenanceTask.Priority.LOW;
        }

        // 解析 UUID
        UUID faultCaseId = null;
        UUID equipmentId = null;
        try {
            if (faultCaseIdStr != null && !faultCaseIdStr.isEmpty()) {
                faultCaseId = UUID.fromString(faultCaseIdStr);
            }
            if (equipmentIdStr != null && !equipmentIdStr.isEmpty()) {
                equipmentId = UUID.fromString(equipmentIdStr);
            }
        } catch (IllegalArgumentException e) {
            log.error("[SchedulingController] Invalid UUID format: {}", e.getMessage());
            return Result.error(400, "无效的ID格式");
        }

        // 创建工单实体
        try {
            String desc = "";
            if (title != null && !title.isEmpty()) {
                desc = title;
                if (description != null && !description.isEmpty()) {
                    desc = title + "\n" + description;
                }
            } else if (description != null && !description.isEmpty()) {
                desc = description;
            }

            WorkOrderEntity entity = WorkOrderEntity.builder()
                    .orderNumber(orderNumber)
                    .description(desc.isEmpty() ? null : desc)
                    .type(com.llmops.integration.scheduling.MaintenanceTask.TaskType.CORRECTIVE)
                    .priority(priority)
                    .status(WorkOrderEntity.WorkOrderStatus.CREATED)
                    .equipmentId(equipmentId)
                    .faultCaseId(faultCaseId)
                    .workspaceId(DEFAULT_WORKSPACE)
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();

            entity = workOrderRepository.save(entity);

            // 初始化 SLA 计时
            try {
                lifecycleService.initializeSLA(entity);
                entity = workOrderRepository.save(entity);
            } catch (Exception e) {
                log.warn("[SchedulingController] SLA初始化失败，不影响工单创建: {}", e.getMessage());
            }

            log.info("[SchedulingController] Created work order from fault case: {}, orderNumber: {}",
                    entity.getId(), entity.getOrderNumber());

            return Result.success(WorkOrder.builder()
                    .id(entity.getId())
                    .orderNumber(entity.getOrderNumber())
                    .status(WorkOrder.WorkOrderStatus.CREATED)
                    .slaDurationMinutes(entity.getSlaDurationMinutes())
                    .slaDueTime(entity.getSlaDueTime())
                    .slaStatus(entity.getSlaStatus())
                    .build());
        } catch (Exception e) {
            log.error("[SchedulingController] Failed to create work order: {}", e.getMessage(), e);
            return Result.error(500, "创建工单失败: " + e.getMessage());
        }
    }

    // ==================== 一键派工接口 ====================

    /**
     * 一键派工：从故障案例创建工单并分派给技术人员
     */
    @PostMapping("/dispatch")
    @Operation(summary = "一键派工", description = "从故障案例创建工单并自动或手动分派给技术人员")
    public Result<WorkOrder> dispatchFromFaultCase(@RequestBody DispatchRequest request) {
        log.info("[SchedulingController] Dispatch from fault case: faultCaseId={}, technicianId={}", 
                request.getFaultCaseId(), request.getTechnicianId());
        
        try {
            UUID workspaceId = request.getWorkspaceId() != null 
                    ? request.getWorkspaceId() 
                    : DEFAULT_WORKSPACE;
            String operatorId = request.getOperatorId() != null ? request.getOperatorId() : "system";
            
            WorkOrderEntity workOrder = dispatchService.dispatch(
                    workspaceId,
                    request.getFaultCaseId(),
                    request.getTechnicianId(),
                    operatorId
            );
            
            log.info("[SchedulingController] Dispatch successful: workOrderId={}, orderNumber={}", 
                    workOrder.getId(), workOrder.getOrderNumber());
            
            return Result.success(WorkOrder.builder()
                    .id(workOrder.getId())
                    .orderNumber(workOrder.getOrderNumber())
                    .status(WorkOrder.WorkOrderStatus.valueOf(workOrder.getStatus().name()))
                    .assignedTechnicianId(workOrder.getAssignedTechnicianId())
                    .assignedTechnicianName(workOrder.getAssignedTechnicianName())
                    .faultCaseId(workOrder.getFaultCaseId())
                    .plannedStartTime(workOrder.getPlannedStartTime())
                    .plannedEndTime(workOrder.getPlannedEndTime())
                    .build());
        } catch (IllegalArgumentException e) {
            log.error("[SchedulingController] Dispatch failed: {}", e.getMessage());
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            log.error("[SchedulingController] Dispatch failed with error: {}", e.getMessage(), e);
            return Result.error(500, "派工失败: " + e.getMessage());
        }
    }

    // ==================== 初始化测试数据 ====================

    /**
     * 初始化测试数据
     */
    @PostMapping("/init-test-data")
    @Operation(summary = "初始化测试数据", description = "创建测试用的任务和技术人员")
    public Result<Map<String, Object>> initTestData() {
        log.info("[SchedulingController] Initializing test data...");
        
        // 检查是否已有数据
        if (technicianRepository.count() > 0) {
            return Result.success(Map.of("message", "测试数据已存在", "skipped", true));
        }

        // 创建技术人员
        List<TechnicianEntity> technicians = Arrays.asList(
                createTechnicianEntity("T001", "张伟", "维修一组"),
                createTechnicianEntity("T002", "李明", "维修一组"),
                createTechnicianEntity("T003", "王芳", "维修二组"),
                createTechnicianEntity("T004", "赵强", "维修二组"),
                createTechnicianEntity("T005", "陈静", "维修三组")
        );
        technicianRepository.saveAll(technicians);

        // 创建任务
        List<MaintenanceTaskEntity> tasks = Arrays.asList(
                createTaskEntity("MT-001", "CNC-003主轴异常维修", MaintenanceTaskEntity.TaskType.CORRECTIVE,
                        MaintenanceTaskEntity.Priority.CRITICAL, "CNC-003", "五轴加工中心-C01", "加工车间-C区",
                        "主轴出现异常振动，需要紧急检修", 120),
                createTaskEntity("MT-002", "ROBOT-001定期保养", MaintenanceTaskEntity.TaskType.PREVENTIVE,
                        MaintenanceTaskEntity.Priority.MEDIUM, "ROBOT-001", "焊接机器人-1号", "焊接车间-1线",
                        "每月例行保养", 60),
                createTaskEntity("MT-003", "PUMP-002压力异常处理", MaintenanceTaskEntity.TaskType.PREDICTIVE,
                        MaintenanceTaskEntity.Priority.HIGH, "PUMP-002", "液压泵站-主泵", "液压站",
                        "预测性维护：压力波动超阈值", 90),
                createTaskEntity("MT-004", "CNC-001导轨润滑维护", MaintenanceTaskEntity.TaskType.PREVENTIVE,
                        MaintenanceTaskEntity.Priority.LOW, "CNC-001", "数控车床-A01", "加工车间-A区",
                        "季度导轨润滑保养", 45),
                createTaskEntity("MT-005", "PRESS-001液压系统检修", MaintenanceTaskEntity.TaskType.CORRECTIVE,
                        MaintenanceTaskEntity.Priority.HIGH, "PRESS-001", "液压冲床-P01", "冲压车间",
                        "液压系统漏油，需要更换密封件", 180),
                createTaskEntity("MT-006", "ROBOT-003焊枪更换", MaintenanceTaskEntity.TaskType.CORRECTIVE,
                        MaintenanceTaskEntity.Priority.MEDIUM, "ROBOT-003", "焊接机器人-3号", "焊接车间-2线",
                        "焊枪损耗达到阈值，需要更换", 60),
                createTaskEntity("MT-007", "AGV-002导航传感器校准", MaintenanceTaskEntity.TaskType.CALIBRATION,
                        MaintenanceTaskEntity.Priority.MEDIUM, "AGV-002", "AGV搬运车-2号", "物流区",
                        "导航传感器偏差校正", 30),
                createTaskEntity("MT-008", "CONV-001传送带张力调整", MaintenanceTaskEntity.TaskType.INSPECTION,
                        MaintenanceTaskEntity.Priority.LOW, "CONV-001", "主传送带-1号线", "装配车间",
                        "传送带张力检测与调整", 40)
        );
        taskRepository.saveAll(tasks);

        log.info("[SchedulingController] Test data initialized: {} technicians, {} tasks", 
                technicians.size(), tasks.size());

        return Result.success(Map.of(
                "message", "测试数据初始化成功",
                "technicians", technicians.size(),
                "tasks", tasks.size()
        ));
    }

    /**
     * 清除所有数据
     */
    @DeleteMapping("/clear-all")
    @Operation(summary = "清除所有数据", description = "清除所有任务、技术人员、工单和排程数据")
    public Result<Void> clearAllData() {
        workOrderRepository.deleteAll();
        taskRepository.deleteAll();
        technicianRepository.deleteAll();
        log.info("[SchedulingController] All data cleared");
        return Result.success(null);
    }

    // ==================== 辅助方法 ====================

    private MaintenanceSchedule.SchedulingParameters getDefaultParameters() {
        return MaintenanceSchedule.SchedulingParameters.builder()
                .optimizationGoal(MaintenanceSchedule.SchedulingParameters.OptimizationGoal.MAXIMIZE_PRIORITY)
                .allowOvertime(true)
                .maxOvertimeMinutes(120)
                .breakMinutesBetweenTasks(15)
                .considerSkillMatch(true)
                .considerLocation(true)
                .build();
    }

    private TechnicianEntity createTechnicianEntity(String code, String name, String team) {
        List<TechnicianEntity.SkillJson> skills = new ArrayList<>();
        if (code.equals("T001") || code.equals("T003")) {
            skills.add(TechnicianEntity.SkillJson.builder().name("电气维修").level("SENIOR").build());
        }
        if (code.equals("T002") || code.equals("T005")) {
            skills.add(TechnicianEntity.SkillJson.builder().name("机械维修").level("EXPERT").build());
            skills.add(TechnicianEntity.SkillJson.builder().name("液压系统").level("SENIOR").build());
        }
        if (code.equals("T004")) {
            skills.add(TechnicianEntity.SkillJson.builder().name("数控机床").level("SENIOR").build());
        }

        return TechnicianEntity.builder()
                .employeeCode(code)
                .name(name)
                .team(team)
                .status(TechnicianEntity.WorkStatus.AVAILABLE)
                .efficiencyFactor(1.0 + Math.random() * 0.2 - 0.1)
                .skills(skills)
                .workspaceId(DEFAULT_WORKSPACE)
                .build();
    }

    private MaintenanceTaskEntity createTaskEntity(String code, String name, 
            MaintenanceTaskEntity.TaskType type, MaintenanceTaskEntity.Priority priority,
            String equipCode, String equipName, String location, String desc, int duration) {
        
        return MaintenanceTaskEntity.builder()
                .code(code)
                .name(name)
                .type(type)
                .priority(priority)
                .equipmentId(UUID.randomUUID())
                .equipmentCode(equipCode)
                .equipmentName(equipName)
                .equipmentLocation(location)
                .description(desc)
                .estimatedDurationMinutes(duration)
                .status(MaintenanceTaskEntity.TaskStatus.PENDING)
                .workspaceId(DEFAULT_WORKSPACE)
                .build();
    }

    // ==================== AI智能派工推荐 ====================

    /**
     * 获取工单的AI派工推荐
     */
    @GetMapping("/ai-recommend/{workOrderId}")
    @Operation(summary = "获取工单的AI派工推荐")
    public Result<com.llmops.integration.service.AIDispatchRecommendationService.DispatchRecommendation> getAIRecommendation(
            @PathVariable UUID workOrderId) {
        return Result.success(aiRecommendationService.recommend(DEFAULT_WORKSPACE, workOrderId));
    }

    /**
     * 批量获取多个工单的AI推荐
     */
    @PostMapping("/ai-recommend/batch")
    @Operation(summary = "批量获取AI派工推荐")
    public Result<List<com.llmops.integration.service.AIDispatchRecommendationService.DispatchRecommendation>> batchGetAIRecommendations(
            @RequestBody List<UUID> workOrderIds) {
        return Result.success(aiRecommendationService.batchRecommend(DEFAULT_WORKSPACE, workOrderIds));
    }

    /**
     * 一键AI派工（自动选择最优技师）
     */
    @PostMapping("/ai-dispatch/{workOrderId}")
    @Operation(summary = "一键AI派工")
    public Result<Map<String, Object>> aiDispatch(
            @PathVariable UUID workOrderId,
            @RequestHeader(value = "X-User-Id", required = false) String operatorId) {
        
        // 获取推荐
        var recommendation = aiRecommendationService.recommend(DEFAULT_WORKSPACE, workOrderId);
        
        if (!recommendation.isHasRecommendation()) {
            return Result.error(recommendation.getReason());
        }

        // 执行派工
        WorkOrderEntity workOrder = workOrderRepository.findById(workOrderId).orElse(null);
        if (workOrder == null) {
            return Result.error("工单不存在");
        }

        // 更新工单
        workOrder.setAssignedTechnicianId(recommendation.getRecommendedTechnicianId());
        workOrder.setPlannedStartTime(recommendation.getEstimatedStartTime());
        workOrder.setPlannedEndTime(recommendation.getEstimatedEndTime());
        workOrder.setStatus(WorkOrderEntity.WorkOrderStatus.ASSIGNED);
        workOrderRepository.save(workOrder);

        // 更新技术人员状态
        technicianRepository.findById(recommendation.getRecommendedTechnicianId()).ifPresent(t -> {
            t.setStatus(TechnicianEntity.WorkStatus.BUSY);
            technicianRepository.save(t);
        });

        return Result.success(Map.of(
                "workOrderId", workOrderId,
                "technicianId", recommendation.getRecommendedTechnicianId(),
                "technicianName", recommendation.getRecommendedTechnicianName(),
                "matchScore", recommendation.getMatchScore(),
                "matchReasons", recommendation.getMatchReasons(),
                "estimatedStartTime", recommendation.getEstimatedStartTime(),
                "estimatedEndTime", recommendation.getEstimatedEndTime()
        ));
    }

    // ==================== 工单生命周期接口 ====================

    /**
     * 接受工单 ASSIGNED → ACCEPTED
     */
    @PutMapping("/work-orders/{workOrderId}/accept")
    @Operation(summary = "接受工单", description = "技术人员接受已指派的工单")
    public Result<WorkOrder> acceptWorkOrder(
            @PathVariable UUID workOrderId,
            @RequestBody AcceptRequest request) {
        try {
            WorkOrderEntity entity = lifecycleService.acceptWorkOrder(
                    workOrderId, request.getTechnicianId(), request.getTechnicianName());
            return Result.success(toWorkOrder(entity));
        } catch (IllegalStateException e) {
            return Result.error(400, e.getMessage());
        } catch (RuntimeException e) {
            return Result.error(404, e.getMessage());
        }
    }

    /**
     * 暂停等待备件 IN_PROGRESS → PENDING_PARTS
     */
    @PutMapping("/work-orders/{workOrderId}/pause-for-parts")
    @Operation(summary = "暂停等待备件", description = "暂停工单等待备件到位，SLA暂停计时")
    public Result<WorkOrder> pauseForParts(
            @PathVariable UUID workOrderId,
            @RequestBody(required = false) ReasonRequest request) {
        try {
            String reason = request != null ? request.getReason() : null;
            WorkOrderEntity entity = lifecycleService.pauseForParts(workOrderId, reason);
            return Result.success(toWorkOrder(entity));
        } catch (IllegalStateException e) {
            return Result.error(400, e.getMessage());
        } catch (RuntimeException e) {
            return Result.error(404, e.getMessage());
        }
    }

    /**
     * 备件到位恢复 PENDING_PARTS → IN_PROGRESS
     */
    @PutMapping("/work-orders/{workOrderId}/resume-from-parts")
    @Operation(summary = "备件到位恢复", description = "备件已到位，恢复工单执行，SLA恢复计时")
    public Result<WorkOrder> resumeFromParts(@PathVariable UUID workOrderId) {
        try {
            WorkOrderEntity entity = lifecycleService.resumeFromParts(workOrderId);
            return Result.success(toWorkOrder(entity));
        } catch (IllegalStateException e) {
            return Result.error(400, e.getMessage());
        } catch (RuntimeException e) {
            return Result.error(404, e.getMessage());
        }
    }

    /**
     * 提交审批 IN_PROGRESS → PENDING_APPROVAL
     */
    @PutMapping("/work-orders/{workOrderId}/submit-for-approval")
    @Operation(summary = "提交审批", description = "工单维修完成，提交审批")
    public Result<WorkOrder> submitForApproval(@PathVariable UUID workOrderId) {
        try {
            WorkOrderEntity entity = lifecycleService.submitForApproval(workOrderId);
            return Result.success(toWorkOrder(entity));
        } catch (IllegalStateException e) {
            return Result.error(400, e.getMessage());
        } catch (RuntimeException e) {
            return Result.error(404, e.getMessage());
        }
    }

    /**
     * 审批通过 PENDING_APPROVAL → COMPLETED
     */
    @PutMapping("/work-orders/{workOrderId}/approve")
    @Operation(summary = "审批通过", description = "审批通过，工单完成")
    public Result<WorkOrder> approveWorkOrder(
            @PathVariable UUID workOrderId,
            @RequestBody(required = false) WorkOrder.MaintenanceResult result) {
        try {
            WorkOrderEntity.ResultJson resultJson = null;
            if (result != null) {
                resultJson = WorkOrderEntity.ResultJson.builder()
                        .successful(result.isSuccessful())
                        .rootCause(result.getRootCause())
                        .solution(result.getSolution())
                        .recommendations(result.getRecommendations())
                        .actualDurationMinutes(result.getActualDurationMinutes())
                        .laborCost(result.getLaborCost())
                        .partsCost(result.getPartsCost())
                        .totalCost(result.getTotalCost())
                        .technicianSignature(result.getTechnicianSignature())
                        .supervisorSignature(result.getSupervisorSignature())
                        .build();
            }
            WorkOrderEntity entity = lifecycleService.approveAndComplete(workOrderId, resultJson);
            return Result.success(toWorkOrder(entity));
        } catch (IllegalStateException e) {
            return Result.error(400, e.getMessage());
        } catch (RuntimeException e) {
            return Result.error(404, e.getMessage());
        }
    }

    /**
     * 审批驳回 PENDING_APPROVAL → IN_PROGRESS
     */
    @PutMapping("/work-orders/{workOrderId}/reject")
    @Operation(summary = "审批驳回", description = "审批驳回，返回执行中状态")
    public Result<WorkOrder> rejectWorkOrder(
            @PathVariable UUID workOrderId,
            @RequestBody ReasonRequest request) {
        try {
            WorkOrderEntity entity = lifecycleService.rejectWorkOrder(
                    workOrderId, request != null ? request.getReason() : null);
            return Result.success(toWorkOrder(entity));
        } catch (IllegalStateException e) {
            return Result.error(400, e.getMessage());
        } catch (RuntimeException e) {
            return Result.error(404, e.getMessage());
        }
    }

    /**
     * 修后验证 COMPLETED → VERIFIED
     */
    @PutMapping("/work-orders/{workOrderId}/verify")
    @Operation(summary = "修后验证", description = "修后验证，对比修前修后设备数据")
    public Result<WorkOrder> verifyWorkOrder(
            @PathVariable UUID workOrderId,
            @RequestBody VerifyRequest request) {
        try {
            WorkOrderEntity entity = lifecycleService.verifyWorkOrder(
                    workOrderId, request.getVerifierId(), request.getVerifierName(),
                    request.getComments(), request.isPassed());
            return Result.success(toWorkOrder(entity));
        } catch (IllegalStateException e) {
            return Result.error(400, e.getMessage());
        } catch (RuntimeException e) {
            return Result.error(404, e.getMessage());
        }
    }

    /**
     * 取消工单
     */
    @PutMapping("/work-orders/{workOrderId}/cancel")
    @Operation(summary = "取消工单", description = "取消非终态工单")
    public Result<WorkOrder> cancelWorkOrder(
            @PathVariable UUID workOrderId,
            @RequestBody ReasonRequest request) {
        try {
            WorkOrderEntity entity = lifecycleService.cancelWorkOrder(
                    workOrderId, request != null ? request.getReason() : null);
            return Result.success(toWorkOrder(entity));
        } catch (IllegalStateException e) {
            return Result.error(400, e.getMessage());
        } catch (RuntimeException e) {
            return Result.error(404, e.getMessage());
        }
    }

    /**
     * 获取工单完整详情（含SLA、验证信息）
     */
    @GetMapping("/work-orders/{workOrderId}/detail")
    @Operation(summary = "获取工单完整详情", description = "获取工单详情，包含SLA计时和验证信息")
    public Result<Map<String, Object>> getWorkOrderDetail(@PathVariable UUID workOrderId) {
        Optional<WorkOrderEntity> entityOpt = workOrderRepository.findById(workOrderId);
        if (entityOpt.isEmpty()) {
            return Result.error(404, "工单不存在");
        }
        WorkOrderEntity e = entityOpt.get();
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("workOrder", toWorkOrder(e));
        detail.put("slaRemainingMinutes", lifecycleService.calculateRemainingMinutes(e));
        detail.put("transitions", lifecycleService.getStatusTransitions(workOrderId).stream()
                .map(t -> Map.of(
                        "fromStatus", t.getFromStatus() != null ? t.getFromStatus() : "",
                        "toStatus", t.getToStatus() != null ? t.getToStatus() : "",
                        "operatorName", t.getOperatorName() != null ? t.getOperatorName() : "",
                        "reason", t.getReason() != null ? t.getReason() : "",
                        "createdAt", t.getCreatedAt() != null ? t.getCreatedAt().toString() : ""
                ))
                .toList());
        return Result.success(detail);
    }

    /**
     * 获取工单状态流转记录
     */
    @GetMapping("/work-orders/{workOrderId}/transitions")
    @Operation(summary = "获取状态流转记录", description = "获取工单的所有状态变更历史")
    public Result<List<WorkOrderStatusTransitionEntity>> getStatusTransitions(@PathVariable UUID workOrderId) {
        return Result.success(lifecycleService.getStatusTransitions(workOrderId));
    }

    /**
     * 获取SLA超时工单
     */
    @GetMapping("/work-orders/sla-breached")
    @Operation(summary = "获取SLA超时工单", description = "获取所有SLA已超时的工单列表")
    public Result<List<WorkOrder>> getSlaBreachedWorkOrders() {
        List<WorkOrderEntity> entities = lifecycleService.getSlaBreachedWorkOrders(DEFAULT_WORKSPACE);
        return Result.success(entities.stream().map(this::toWorkOrder).toList());
    }

    /**
     * 获取SLA即将超时工单（15分钟内）
     */
    @GetMapping("/work-orders/sla-warning")
    @Operation(summary = "获取SLA预警工单", description = "获取15分钟内即将SLA超时的工单列表")
    public Result<List<WorkOrder>> getSlaWarningWorkOrders() {
        List<WorkOrderEntity> entities = lifecycleService.getSlaWarningWorkOrders(DEFAULT_WORKSPACE);
        return Result.success(entities.stream().map(this::toWorkOrder).toList());
    }

    // ==================== 备件关联接口 ====================

    /**
     * 为工单预留备件
     */
    @PostMapping("/work-orders/{workOrderId}/parts/reserve")
    @Operation(summary = "预留备件", description = "为工单预留备件，自动检查库存")
    public Result<PartReservationEntity> reservePart(
            @PathVariable UUID workOrderId,
            @RequestBody ReservePartRequest request) {
        try {
            PartReservationEntity reservation = partReservationService.reservePart(
                    workOrderId, request.getPartId(), request.getPartCode(),
                    request.getPartName(), request.getPartCategory(),
                    request.getQuantity(), request.getUnitPrice(),
                    request.getReason(), request.getReservedByName());
            return Result.success(reservation);
        } catch (RuntimeException e) {
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 记录备件使用
     */
    @PutMapping("/work-orders/parts/{reservationId}/use")
    @Operation(summary = "记录备件使用", description = "记录工单实际使用的备件数量")
    public Result<PartReservationEntity> usePart(
            @PathVariable UUID reservationId,
            @RequestBody UsePartRequest request) {
        try {
            return Result.success(partReservationService.usePart(reservationId, request.getQuantity()));
        } catch (RuntimeException e) {
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 归还备件
     */
    @PutMapping("/work-orders/parts/{reservationId}/return")
    @Operation(summary = "归还备件", description = "归还未使用的备件，恢复库存")
    public Result<PartReservationEntity> returnPart(
            @PathVariable UUID reservationId,
            @RequestBody UsePartRequest request) {
        try {
            return Result.success(partReservationService.returnPart(reservationId, request.getQuantity()));
        } catch (RuntimeException e) {
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 取消备件预留
     */
    @PutMapping("/work-orders/parts/{reservationId}/cancel")
    @Operation(summary = "取消备件预留", description = "取消预留，释放库存")
    public Result<Void> cancelReservation(@PathVariable UUID reservationId) {
        try {
            partReservationService.cancelReservation(reservationId);
            return Result.success(null);
        } catch (RuntimeException e) {
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 获取工单的备件预留列表
     */
    @GetMapping("/work-orders/{workOrderId}/parts")
    @Operation(summary = "获取工单备件列表", description = "获取工单关联的所有备件预留记录")
    public Result<List<PartReservationEntity>> getWorkOrderParts(@PathVariable UUID workOrderId) {
        return Result.success(partReservationService.getWorkOrderReservations(workOrderId));
    }

    /**
     * 搜索备件
     */
    @GetMapping("/parts/search")
    @Operation(summary = "搜索备件", description = "按关键词搜索备件信息")
    public Result<List<Map<String, Object>>> searchParts(@RequestParam String keyword) {
        var parts = partReservationService.searchParts(keyword, DEFAULT_WORKSPACE);
        return Result.success(parts.stream().map(p -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", p.id());
            map.put("partCode", p.partCode());
            map.put("partName", p.partName());
            map.put("category", p.category());
            map.put("specification", p.specification());
            map.put("unitPrice", p.unitPrice());
            return map;
        }).toList());
    }

    // ==================== DTO ====================

    @lombok.Data
    public static class SchedulingRequest {
        private List<MaintenanceTask> tasks;
        private List<Technician> technicians;
        private MaintenanceSchedule.SchedulingParameters parameters;
    }

    @lombok.Data
    public static class AssignRequest {
        private UUID technicianId;
        private String technicianName;
        private LocalDateTime plannedStartTime;
        private LocalDateTime plannedEndTime;
    }

    @lombok.Data
    public static class DispatchRequest {
        private UUID faultCaseId;
        private UUID technicianId;  // 可选，为空则自动选择
        private UUID workspaceId;
        private String operatorId;
    }

    @lombok.Data
    public static class AcceptRequest {
        private UUID technicianId;
        private String technicianName;
    }

    @lombok.Data
    public static class ReasonRequest {
        private String reason;
    }

    @lombok.Data
    public static class VerifyRequest {
        private UUID verifierId;
        private String verifierName;
        private String comments;
        private boolean passed;
    }

    @lombok.Data
    public static class ReservePartRequest {
        private UUID partId;
        private String partCode;
        private String partName;
        private String partCategory;
        private int quantity;
        private java.math.BigDecimal unitPrice;
        private String reason;
        private String reservedByName;
    }

    @lombok.Data
    public static class UsePartRequest {
        private int quantity;
    }

    // ==================== Entity → DTO 转换 ====================

    private WorkOrder toWorkOrder(WorkOrderEntity e) {
        WorkOrder.VerificationResult vr = null;
        if (e.getVerificationResult() != null) {
            var src = e.getVerificationResult();
            vr = WorkOrder.VerificationResult.builder()
                    .passed(src.isPassed())
                    .verifierName(src.getVerifierName())
                    .verifierComments(src.getVerifierComments())
                    .preRepairScore(src.getPreRepairScore())
                    .postRepairScore(src.getPostRepairScore())
                    .sensorComparisons(src.getSensorComparisons() != null
                            ? src.getSensorComparisons().stream()
                            .map(sc -> WorkOrder.SensorComparison.builder()
                                    .sensorCode(sc.getSensorCode())
                                    .sensorName(sc.getSensorName())
                                    .preValue(sc.getPreValue())
                                    .postValue(sc.getPostValue())
                                    .unit(sc.getUnit())
                                    .normal(sc.isNormal())
                                    .build())
                            .toList()
                            : List.of())
                    .verifiedAt(src.getVerifiedAt())
                    .build();
        }

        WorkOrder.PreRepairSnapshot snapshot = null;
        if (e.getPreRepairSnapshot() != null) {
            snapshot = WorkOrder.PreRepairSnapshot.builder()
                    .healthScore(e.getPreRepairSnapshot().getHealthScore())
                    .healthLevel(e.getPreRepairSnapshot().getHealthLevel())
                    .snapshotAt(e.getPreRepairSnapshot().getSnapshotAt())
                    .build();
        }

        return WorkOrder.builder()
                .id(e.getId())
                .orderNumber(e.getOrderNumber())
                .taskId(e.getTaskId())
                .type(e.getType())
                .priority(e.getPriority())
                .status(WorkOrder.WorkOrderStatus.valueOf(e.getStatus().name()))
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
                // SLA
                .slaDurationMinutes(e.getSlaDurationMinutes())
                .slaDueTime(e.getSlaDueTime())
                .slaPausedTotalMinutes(e.getSlaPausedTotalMinutes())
                .slaStatus(e.getSlaStatus())
                .slaRemainingMinutes(lifecycleService.calculateRemainingMinutes(e))
                // 验证
                .acceptedAt(e.getAcceptedAt())
                .verifiedAt(e.getVerifiedAt())
                .verifiedBy(e.getVerifiedBy())
                .verificationResult(vr)
                .preRepairSnapshot(snapshot)
                .build();
    }

    // ==================== 签字确认 ====================

    @PostMapping("/work-orders/{id}/sign")
    @Operation(summary = "工单签字确认")
    public Result<SignatureDTO.SignatureInfo> signWorkOrder(
            @PathVariable UUID id,
            @RequestBody SignatureDTO.SignRequest request) {
        return Result.success(lifecycleService.signWorkOrder(id, request));
    }

    @GetMapping("/work-orders/{id}/signature")
    @Operation(summary = "获取工单签字信息")
    public Result<SignatureDTO.SignatureInfo> getWorkOrderSignature(
            @PathVariable UUID id) {
        return Result.success(lifecycleService.getSignatureInfo(id));
    }
}