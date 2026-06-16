package com.llmops.integration.service;

import com.llmops.common.feign.EquipmentSensorClient;
import com.llmops.integration.dto.SignatureDTO;
import com.llmops.integration.entity.WorkOrderEntity;
import com.llmops.integration.entity.WorkOrderEntity.*;
import com.llmops.integration.entity.WorkOrderStatusTransitionEntity;
import com.llmops.integration.repository.WorkOrderRepository;
import com.llmops.integration.repository.WorkOrderStatusTransitionRepository;
import com.llmops.integration.scheduling.MaintenanceTask;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 工单全生命周期服务
 * 管理状态流转、SLA计时、修前快照采集
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkOrderLifecycleService {

    private final WorkOrderRepository workOrderRepository;
    private final WorkOrderStatusTransitionRepository transitionRepository;
    private final EquipmentSensorClient equipmentSensorClient;

    // ========== SLA优先级默认时长（分钟） ==========
    private static final Map<MaintenanceTask.Priority, Integer> SLA_DURATION_MAP = Map.of(
            MaintenanceTask.Priority.CRITICAL, 60,
            MaintenanceTask.Priority.HIGH, 120,
            MaintenanceTask.Priority.MEDIUM, 240,
            MaintenanceTask.Priority.LOW, 480
    );

    // ========== 合法状态转换映射 ==========
    private static final Map<WorkOrderStatus, Set<WorkOrderStatus>> ALLOWED_TRANSITIONS = Map.of(
            WorkOrderStatus.CREATED, Set.of(WorkOrderStatus.ASSIGNED, WorkOrderStatus.CANCELLED),
            WorkOrderStatus.ASSIGNED, Set.of(WorkOrderStatus.ACCEPTED, WorkOrderStatus.CANCELLED),
            WorkOrderStatus.ACCEPTED, Set.of(WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.CANCELLED),
            WorkOrderStatus.IN_PROGRESS, Set.of(WorkOrderStatus.PENDING_PARTS, WorkOrderStatus.PENDING_APPROVAL,
                    WorkOrderStatus.COMPLETED, WorkOrderStatus.CANCELLED),
            WorkOrderStatus.PENDING_PARTS, Set.of(WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.CANCELLED),
            WorkOrderStatus.PENDING_APPROVAL, Set.of(WorkOrderStatus.COMPLETED, WorkOrderStatus.IN_PROGRESS,
                    WorkOrderStatus.CANCELLED),
            WorkOrderStatus.COMPLETED, Set.of(WorkOrderStatus.VERIFIED)
    );

    // ==================== SLA 管理 ====================

    /**
     * 初始化SLA计时（工单创建/指派时调用）
     */
    public void initializeSLA(WorkOrderEntity workOrder) {
        Integer duration = SLA_DURATION_MAP.getOrDefault(workOrder.getPriority(), 240);
        workOrder.setSlaDurationMinutes(duration);
        workOrder.setSlaDueTime(workOrder.getCreatedAt().plusMinutes(duration));
        workOrder.setSlaPausedTotalMinutes(0);
        workOrder.setSlaStatus(SlaStatus.ACTIVE.name());
        log.info("工单[{}] SLA初始化: 优先级={}, 时长={}min, 到期={}",
                workOrder.getOrderNumber(), workOrder.getPriority(), duration, workOrder.getSlaDueTime());
    }

    /**
     * 暂停SLA（进入PENDING_PARTS/PENDING_APPROVAL时）
     */
    public void pauseSLA(WorkOrderEntity workOrder) {
        if (!SlaStatus.ACTIVE.name().equals(workOrder.getSlaStatus())) return;
        workOrder.setSlaPausedAt(LocalDateTime.now());
        workOrder.setSlaStatus(SlaStatus.PAUSED.name());
    }

    /**
     * 恢复SLA（从PENDING_PARTS/PENDING_APPROVAL恢复时）
     */
    public void resumeSLA(WorkOrderEntity workOrder) {
        if (!SlaStatus.PAUSED.name().equals(workOrder.getSlaStatus())) return;
        LocalDateTime pausedAt = workOrder.getSlaPausedAt();
        if (pausedAt != null) {
            long pauseMinutes = java.time.Duration.between(pausedAt, LocalDateTime.now()).toMinutes();
            int totalPaused = (workOrder.getSlaPausedTotalMinutes() != null ? workOrder.getSlaPausedTotalMinutes() : 0)
                    + (int) pauseMinutes;
            workOrder.setSlaPausedTotalMinutes(totalPaused);
            // 延长到期时间
            workOrder.setSlaDueTime(workOrder.getSlaDueTime().plusMinutes(pauseMinutes));
        }
        workOrder.setSlaPausedAt(null);
        workOrder.setSlaStatus(SlaStatus.ACTIVE.name());
    }

    /**
     * 标记SLA完成（工单完成时）
     */
    public void finalizeSLA(WorkOrderEntity workOrder) {
        if (SlaStatus.PAUSED.name().equals(workOrder.getSlaStatus())) {
            resumeSLA(workOrder);
        }
        boolean breached = LocalDateTime.now().isAfter(workOrder.getSlaDueTime());
        workOrder.setSlaStatus(breached ? SlaStatus.BREACHED.name() : SlaStatus.MET.name());
    }

    /**
     * 计算SLA剩余分钟数
     */
    public long calculateRemainingMinutes(WorkOrderEntity workOrder) {
        if (workOrder.getSlaDueTime() == null) return -1;
        if (SlaStatus.PAUSED.name().equals(workOrder.getSlaStatus())) {
            // 暂停状态：返回暂停时的剩余时间
            long elapsedBeforePause = java.time.Duration.between(
                    workOrder.getCreatedAt(), workOrder.getSlaPausedAt()).toMinutes()
                    - (workOrder.getSlaPausedTotalMinutes() != null ? workOrder.getSlaPausedTotalMinutes() : 0);
            return workOrder.getSlaDurationMinutes() - elapsedBeforePause;
        }
        if (SlaStatus.MET.name().equals(workOrder.getSlaStatus()) ||
                SlaStatus.BREACHED.name().equals(workOrder.getSlaStatus())) {
            long diff = java.time.Duration.between(LocalDateTime.now(), workOrder.getSlaDueTime()).toMinutes();
            return diff;
        }
        // ACTIVE状态
        long elapsed = java.time.Duration.between(workOrder.getCreatedAt(), LocalDateTime.now()).toMinutes()
                - (workOrder.getSlaPausedTotalMinutes() != null ? workOrder.getSlaPausedTotalMinutes() : 0);
        return workOrder.getSlaDurationMinutes() - elapsed;
    }

    // ==================== 状态流转 ====================

    /**
     * 接受工单 ASSIGNED → ACCEPTED
     */
    @Transactional
    public WorkOrderEntity acceptWorkOrder(UUID workOrderId, UUID technicianId, String technicianName) {
        WorkOrderEntity wo = findOrThrow(workOrderId);
        validateTransition(wo, WorkOrderStatus.ACCEPTED);
        wo.setStatus(WorkOrderStatus.ACCEPTED);
        wo.setAcceptedAt(LocalDateTime.now());
        recordTransition(wo, WorkOrderStatus.ASSIGNED, WorkOrderStatus.ACCEPTED,
                technicianId != null ? technicianId.toString() : null, technicianName, "技术人员接受工单");
        return workOrderRepository.save(wo);
    }

    /**
     * 暂停等待备件 IN_PROGRESS → PENDING_PARTS
     */
    @Transactional
    public WorkOrderEntity pauseForParts(UUID workOrderId, String reason) {
        WorkOrderEntity wo = findOrThrow(workOrderId);
        validateTransition(wo, WorkOrderStatus.PENDING_PARTS);
        pauseSLA(wo);
        wo.setStatus(WorkOrderStatus.PENDING_PARTS);
        recordTransition(wo, WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.PENDING_PARTS,
                null, null, reason != null ? reason : "等待备件");
        return workOrderRepository.save(wo);
    }

    /**
     * 备件到位恢复 PENDING_PARTS → IN_PROGRESS
     */
    @Transactional
    public WorkOrderEntity resumeFromParts(UUID workOrderId) {
        WorkOrderEntity wo = findOrThrow(workOrderId);
        validateTransition(wo, WorkOrderStatus.IN_PROGRESS);
        resumeSLA(wo);
        wo.setStatus(WorkOrderStatus.IN_PROGRESS);
        recordTransition(wo, WorkOrderStatus.PENDING_PARTS, WorkOrderStatus.IN_PROGRESS,
                null, null, "备件已到位，恢复执行");
        return workOrderRepository.save(wo);
    }

    /**
     * 提交审批 IN_PROGRESS → PENDING_APPROVAL
     */
    @Transactional
    public WorkOrderEntity submitForApproval(UUID workOrderId) {
        WorkOrderEntity wo = findOrThrow(workOrderId);
        validateTransition(wo, WorkOrderStatus.PENDING_APPROVAL);
        pauseSLA(wo);
        wo.setStatus(WorkOrderStatus.PENDING_APPROVAL);
        recordTransition(wo, WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.PENDING_APPROVAL,
                null, null, "提交审批");
        return workOrderRepository.save(wo);
    }

    /**
     * 审批通过 PENDING_APPROVAL → COMPLETED
     */
    @Transactional
    public WorkOrderEntity approveAndComplete(UUID workOrderId, ResultJson result) {
        WorkOrderEntity wo = findOrThrow(workOrderId);
        validateTransition(wo, WorkOrderStatus.COMPLETED);
        resumeSLA(wo);
        finalizeSLA(wo);
        wo.setStatus(WorkOrderStatus.COMPLETED);
        wo.setActualEndTime(LocalDateTime.now());
        wo.setCompletedAt(LocalDateTime.now());
        if (result != null) {
            wo.setResult(result);
        }
        recordTransition(wo, WorkOrderStatus.PENDING_APPROVAL, WorkOrderStatus.COMPLETED,
                null, null, "审批通过，工单完成");
        return workOrderRepository.save(wo);
    }

    /**
     * 审批驳回 PENDING_APPROVAL → IN_PROGRESS
     */
    @Transactional
    public WorkOrderEntity rejectWorkOrder(UUID workOrderId, String reason) {
        WorkOrderEntity wo = findOrThrow(workOrderId);
        validateTransition(wo, WorkOrderStatus.IN_PROGRESS);
        resumeSLA(wo);
        wo.setStatus(WorkOrderStatus.IN_PROGRESS);
        recordTransition(wo, WorkOrderStatus.PENDING_APPROVAL, WorkOrderStatus.IN_PROGRESS,
                null, null, reason != null ? reason : "审批驳回，返工");
        return workOrderRepository.save(wo);
    }

    /**
     * 直接完成工单 IN_PROGRESS → COMPLETED
     */
    @Transactional
    public WorkOrderEntity completeWorkOrder(UUID workOrderId, ResultJson result) {
        WorkOrderEntity wo = findOrThrow(workOrderId);
        validateTransition(wo, WorkOrderStatus.COMPLETED);
        finalizeSLA(wo);
        wo.setStatus(WorkOrderStatus.COMPLETED);
        wo.setActualEndTime(LocalDateTime.now());
        wo.setCompletedAt(LocalDateTime.now());
        if (result != null) {
            wo.setResult(result);
        }
        recordTransition(wo, WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.COMPLETED,
                null, null, "工单完成");
        return workOrderRepository.save(wo);
    }

    /**
     * 修后验证 COMPLETED → VERIFIED
     */
    @Transactional
    public WorkOrderEntity verifyWorkOrder(UUID workOrderId, UUID verifierId, String verifierName,
                                           String comments, boolean passed) {
        WorkOrderEntity wo = findOrThrow(workOrderId);
        validateTransition(wo, WorkOrderStatus.VERIFIED);

        // 采集修后快照
        EquipmentSnapshotJson postSnapshot = captureEquipmentSnapshot(wo.getEquipmentId());

        // 生成对比数据
        VerificationResultJson verificationResult = buildVerificationResult(
                wo.getPreRepairSnapshot(), postSnapshot, verifierName, comments, passed);

        wo.setStatus(WorkOrderStatus.VERIFIED);
        wo.setVerifiedAt(LocalDateTime.now());
        wo.setVerifiedBy(verifierId);
        wo.setVerificationResult(verificationResult);
        recordTransition(wo, WorkOrderStatus.COMPLETED, WorkOrderStatus.VERIFIED,
                verifierId != null ? verifierId.toString() : null, verifierName,
                passed ? "验证通过" : "验证不通过: " + (comments != null ? comments : ""));
        return workOrderRepository.save(wo);
    }

    /**
     * 取消工单 任意非终态 → CANCELLED
     */
    @Transactional
    public WorkOrderEntity cancelWorkOrder(UUID workOrderId, String reason) {
        WorkOrderEntity wo = findOrThrow(workOrderId);
        if (wo.getStatus() == WorkOrderStatus.COMPLETED || wo.getStatus() == WorkOrderStatus.VERIFIED
                || wo.getStatus() == WorkOrderStatus.CANCELLED) {
            throw new IllegalStateException("工单状态为" + wo.getStatus() + "，无法取消");
        }
        if (SlaStatus.PAUSED.name().equals(wo.getSlaStatus())) {
            resumeSLA(wo);
        }
        wo.setSlaStatus(SlaStatus.BREACHED.name());
        WorkOrderStatus fromStatus = wo.getStatus();
        wo.setStatus(WorkOrderStatus.CANCELLED);
        recordTransition(wo, fromStatus, WorkOrderStatus.CANCELLED,
                null, null, reason != null ? reason : "取消工单");
        return workOrderRepository.save(wo);
    }

    // ==================== 修前快照 ====================

    /**
     * 采集修前设备快照（工单开始执行时调用）
     */
    public void capturePreRepairSnapshot(UUID workOrderId) {
        WorkOrderEntity wo = findOrThrow(workOrderId);
        EquipmentSnapshotJson snapshot = captureEquipmentSnapshot(wo.getEquipmentId());
        wo.setPreRepairSnapshot(snapshot);
        workOrderRepository.save(wo);
        log.info("工单[{}] 已采集修前快照: healthScore={}",
                wo.getOrderNumber(), snapshot != null ? snapshot.getHealthScore() : null);
    }

    // ==================== 查询 ====================

    /**
     * 获取工单状态时间线
     */
    public List<WorkOrderStatusTransitionEntity> getStatusTransitions(UUID workOrderId) {
        return transitionRepository.findByWorkOrderIdOrderByCreatedAtAsc(workOrderId);
    }

    /**
     * 获取SLA超时工单
     */
    public List<WorkOrderEntity> getSlaBreachedWorkOrders(UUID workspaceId) {
        List<WorkOrderEntity> activeOrders = workOrderRepository.findByWorkspaceId(workspaceId);
        return activeOrders.stream()
                .filter(wo -> SlaStatus.ACTIVE.name().equals(wo.getSlaStatus())
                        && wo.getSlaDueTime() != null
                        && LocalDateTime.now().isAfter(wo.getSlaDueTime()))
                .toList();
    }

    /**
     * 获取SLA即将超时工单（15分钟内）
     */
    public List<WorkOrderEntity> getSlaWarningWorkOrders(UUID workspaceId) {
        LocalDateTime warningThreshold = LocalDateTime.now().plusMinutes(15);
        List<WorkOrderEntity> activeOrders = workOrderRepository.findByWorkspaceId(workspaceId);
        return activeOrders.stream()
                .filter(wo -> SlaStatus.ACTIVE.name().equals(wo.getSlaStatus())
                        && wo.getSlaDueTime() != null
                        && wo.getSlaDueTime().isBefore(warningThreshold)
                        && wo.getSlaDueTime().isAfter(LocalDateTime.now()))
                .toList();
    }

    // ==================== 私有方法 ====================

    private WorkOrderEntity findOrThrow(UUID workOrderId) {
        return workOrderRepository.findById(workOrderId)
                .orElseThrow(() -> new RuntimeException("工单不存在: " + workOrderId));
    }

    private void validateTransition(WorkOrderEntity wo, WorkOrderStatus targetStatus) {
        Set<WorkOrderStatus> allowed = ALLOWED_TRANSITIONS.getOrDefault(wo.getStatus(), Set.of());
        if (!allowed.contains(targetStatus)) {
            throw new IllegalStateException(
                    String.format("工单[%s]不允许从%s转换到%s，允许的目标状态: %s",
                            wo.getOrderNumber(), wo.getStatus(), targetStatus, allowed));
        }
    }

    private void recordTransition(WorkOrderEntity wo, WorkOrderStatus from, WorkOrderStatus to,
                                  String operatorId, String operatorName, String reason) {
        WorkOrderStatusTransitionEntity transition = WorkOrderStatusTransitionEntity.builder()
                .workOrderId(wo.getId())
                .fromStatus(from != null ? from.name() : null)
                .toStatus(to.name())
                .operatorId(operatorId)
                .operatorName(operatorName)
                .reason(reason)
                .workspaceId(wo.getWorkspaceId())
                .build();
        transitionRepository.save(transition);
        log.info("工单[{}] 状态流转: {} → {}, 原因: {}",
                wo.getOrderNumber(), from, to, reason);
    }

    /**
     * 采集设备当前快照
     */
    private EquipmentSnapshotJson captureEquipmentSnapshot(UUID equipmentId) {
        try {
            Double healthScore = null;
            String healthLevel = null;
            List<SensorReadingJson> readings = new ArrayList<>();

            // 获取健康评分
            try {
                var healthResponse = equipmentSensorClient.getEquipmentHealthScore(equipmentId);
                if (healthResponse != null && healthResponse.getData() != null) {
                    var health = healthResponse.getData();
                    healthScore = health.score();
                    healthLevel = health.status();
                }
            } catch (Exception e) {
                log.warn("获取健康评分失败: {}", e.getMessage());
            }

            // 获取传感器读数
            try {
                var sensorResponse = equipmentSensorClient.getLatestSensorData(equipmentId);
                if (sensorResponse != null && sensorResponse.getData() != null) {
                    for (var r : sensorResponse.getData()) {
                        readings.add(SensorReadingJson.builder()
                                .sensorCode(r.sensorCode())
                                .value(r.value())
                                .unit(r.unit())
                                .abnormal(r.isAbnormal())
                                .build());
                    }
                }
            } catch (Exception e) {
                log.warn("获取传感器数据失败: {}", e.getMessage());
            }

            return EquipmentSnapshotJson.builder()
                    .healthScore(healthScore)
                    .healthLevel(healthLevel)
                    .sensorReadings(readings)
                    .snapshotAt(LocalDateTime.now())
                    .build();
        } catch (Exception e) {
            log.error("采集设备快照失败: {}", e.getMessage());
            return EquipmentSnapshotJson.builder()
                    .snapshotAt(LocalDateTime.now())
                    .sensorReadings(List.of())
                    .build();
        }
    }

    /**
     * 构建验证结果（含修前修后对比）
     */
    private VerificationResultJson buildVerificationResult(
            EquipmentSnapshotJson preSnapshot, EquipmentSnapshotJson postSnapshot,
            String verifierName, String comments, boolean passed) {

        List<SensorComparisonJson> comparisons = new ArrayList<>();
        if (preSnapshot != null && postSnapshot != null
                && preSnapshot.getSensorReadings() != null && postSnapshot.getSensorReadings() != null) {
            Map<String, SensorReadingJson> postMap = new HashMap<>();
            for (SensorReadingJson r : postSnapshot.getSensorReadings()) {
                postMap.put(r.getSensorCode(), r);
            }
            for (SensorReadingJson pre : preSnapshot.getSensorReadings()) {
                SensorReadingJson post = postMap.get(pre.getSensorCode());
                if (post != null) {
                    comparisons.add(SensorComparisonJson.builder()
                            .sensorCode(pre.getSensorCode())
                            .sensorName(pre.getSensorCode())
                            .preValue(pre.getValue())
                            .postValue(post.getValue())
                            .unit(pre.getUnit())
                            .normal(!post.isAbnormal())
                            .build());
                }
            }
        }

        return VerificationResultJson.builder()
                .passed(passed)
                .verifierName(verifierName)
                .verifierComments(comments)
                .preRepairScore(preSnapshot != null ? preSnapshot.getHealthScore() : null)
                .postRepairScore(postSnapshot != null ? postSnapshot.getHealthScore() : null)
                .sensorComparisons(comparisons)
                .verifiedAt(LocalDateTime.now())
                .build();
    }

    // ==================== 签字确认 ====================

    @Transactional
    public SignatureDTO.SignatureInfo signWorkOrder(UUID workOrderId, SignatureDTO.SignRequest request) {
        WorkOrderEntity wo = workOrderRepository.findById(workOrderId)
                .orElseThrow(() -> new RuntimeException("工单不存在: " + workOrderId));

        if (wo.getStatus() != WorkOrderStatus.COMPLETED
                && wo.getStatus() != WorkOrderStatus.PENDING_APPROVAL) {
            throw new IllegalStateException("只有已完成或待审批的工单可以签字");
        }

        ResultJson result = wo.getResult();
        if (result == null) {
            result = ResultJson.builder().build();
        }

        SignatureTimestampsJson timestamps = result.getSignatureTimestamps();
        if (timestamps == null) {
            timestamps = SignatureTimestampsJson.builder().build();
        }

        String signerType = request.getSignerType();
        if ("TECHNICIAN".equals(signerType)) {
            result.setTechnicianSignature(request.getSignatureBase64());
            timestamps.setTechnicianSignedAt(LocalDateTime.now().toString());
        } else if ("SUPERVISOR".equals(signerType)) {
            result.setSupervisorSignature(request.getSignatureBase64());
            timestamps.setSupervisorSignedAt(LocalDateTime.now().toString());
        } else {
            throw new IllegalArgumentException("无效的签字人类型: " + signerType);
        }

        result.setSignatureTimestamps(timestamps);
        wo.setResult(result);
        wo.setUpdatedAt(LocalDateTime.now());
        workOrderRepository.save(wo);

        return buildSignatureInfo(wo);
    }

    public SignatureDTO.SignatureInfo getSignatureInfo(UUID workOrderId) {
        WorkOrderEntity wo = workOrderRepository.findById(workOrderId)
                .orElseThrow(() -> new RuntimeException("工单不存在: " + workOrderId));
        return buildSignatureInfo(wo);
    }

    private SignatureDTO.SignatureInfo buildSignatureInfo(WorkOrderEntity wo) {
        ResultJson result = wo.getResult();
        SignatureTimestampsJson timestamps = result != null ? result.getSignatureTimestamps() : null;

        return SignatureDTO.SignatureInfo.builder()
                .technicianSignature(result != null ? result.getTechnicianSignature() : null)
                .supervisorSignature(result != null ? result.getSupervisorSignature() : null)
                .technicianSignedAt(timestamps != null ? timestamps.getTechnicianSignedAt() : null)
                .supervisorSignedAt(timestamps != null ? timestamps.getSupervisorSignedAt() : null)
                .build();
    }
}
