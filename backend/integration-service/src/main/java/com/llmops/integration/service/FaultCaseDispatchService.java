package com.llmops.integration.service;

import com.llmops.common.feign.FaultCaseClient;
import com.llmops.common.result.Result;
import com.llmops.integration.entity.TechnicianEntity;
import com.llmops.integration.entity.TechnicianEntity.WorkStatus;
import com.llmops.integration.entity.WorkOrderEntity;
import com.llmops.integration.entity.WorkOrderEntity.CitationJson;
import com.llmops.integration.entity.WorkOrderEntity.StepJson;
import com.llmops.integration.repository.TechnicianRepository;
import com.llmops.integration.repository.WorkOrderRepository;
import com.llmops.integration.scheduling.MaintenanceTask;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 故障案例一键派工服务
 * 
 * 实现从故障案例创建工单的核心逻辑
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FaultCaseDispatchService {

    private final FaultCaseClient faultCaseClient;
    private final WorkOrderRepository workOrderRepository;
    private final TechnicianRepository technicianRepository;

    /**
     * 一键派工：从故障案例创建工单
     * 
     * @param workspaceId 工作空间ID
     * @param faultCaseId 故障案例ID
     * @param technicianId 指定的技术人员ID（可选，为空则自动选择）
     * @param operatorId 操作人ID
     * @return 创建的工单实体
     */
    @Transactional
    public WorkOrderEntity dispatch(UUID workspaceId, UUID faultCaseId, UUID technicianId, String operatorId) {
        log.info("[Dispatch] Starting dispatch: faultCaseId={}, technicianId={}, operator={}", 
                faultCaseId, technicianId, operatorId);

        // 1. 获取故障案例信息
        Result<Map<String, Object>> result = faultCaseClient.getFaultCase(faultCaseId, workspaceId);
        if (result == null || result.getData() == null) {
            throw new IllegalArgumentException("无法获取故障案例信息: " + faultCaseId);
        }

        Map<String, Object> faultCase = result.getData();
        log.info("[Dispatch] Got fault case: {}", faultCase.get("title"));

        // 检查是否已派工
        Object workOrderIdObj = faultCase.get("workOrderId");
        if (workOrderIdObj != null) {
            throw new IllegalArgumentException("故障案例已派工，工单ID: " + workOrderIdObj);
        }

        // 2. 选择技术人员
        TechnicianEntity technician = selectTechnician(workspaceId, technicianId);
        if (technician == null) {
            throw new IllegalArgumentException("没有可用的技术人员");
        }
        log.info("[Dispatch] Selected technician: {} ({})", technician.getName(), technician.getEmployeeCode());

        // 3. 创建工单
        WorkOrderEntity workOrder = createWorkOrder(workspaceId, faultCase, technician);
        workOrder = workOrderRepository.save(workOrder);
        log.info("[Dispatch] Created work order: {}", workOrder.getOrderNumber());

        // 4. 更新技术人员状态
        technician.setStatus(WorkStatus.BUSY);
        technician.setCurrentTaskId(workOrder.getId());
        technicianRepository.save(technician);
        log.info("[Dispatch] Updated technician status to BUSY");

        // 5. 更新故障案例的 workOrderId
        Map<String, Object> updateRequest = new HashMap<>();
        updateRequest.put("workOrderId", workOrder.getId());
        faultCaseClient.updateWorkOrderId(faultCaseId, workspaceId, operatorId, updateRequest);
        log.info("[Dispatch] Updated fault case with workOrderId");

        return workOrder;
    }

    /**
     * 自动选择最佳技术人员
     */
    private TechnicianEntity selectTechnician(UUID workspaceId, UUID specifiedTechnicianId) {
        if (specifiedTechnicianId != null) {
            // 使用指定的技术人员
            Optional<TechnicianEntity> technician = technicianRepository.findById(specifiedTechnicianId);
            if (technician.isPresent()) {
                TechnicianEntity t = technician.get();
                if (t.getStatus() != WorkStatus.AVAILABLE) {
                    throw new IllegalArgumentException("指定的技术人员当前不可用: " + t.getName());
                }
                return t;
            }
            throw new IllegalArgumentException("指定的技术人员不存在: " + specifiedTechnicianId);
        }

        // 自动选择：查找状态为 AVAILABLE 的技术人员
        List<TechnicianEntity> availableTechnicians = technicianRepository.findByWorkspaceId(workspaceId).stream()
                .filter(t -> t.getStatus() == WorkStatus.AVAILABLE)
                .collect(Collectors.toList());

        if (availableTechnicians.isEmpty()) {
            return null;
        }

        // 按今日工作时长排序，选择工作时间最少的
        return availableTechnicians.stream()
                .min(Comparator.comparingInt(t -> t.getTodayWorkedMinutes() != null ? t.getTodayWorkedMinutes() : 0))
                .orElse(availableTechnicians.get(0));
    }

    /**
     * 创建工单实体
     */
    @SuppressWarnings("unchecked")
    private WorkOrderEntity createWorkOrder(UUID workspaceId, Map<String, Object> faultCase, 
                                            TechnicianEntity technician) {
        // 提取 SOP 步骤
        Object sopStepsObj = faultCase.get("sopSteps");
        List<Map<String, Object>> sopStepsList = (sopStepsObj instanceof List<?> list) 
                ? (List<Map<String, Object>>) list 
                : Collections.emptyList();
        List<StepJson> steps = extractSopSteps(sopStepsList);

        // 提取诊断置信度
        Double diagnosisConfidence = null;
        Object confObj = faultCase.get("diagnosisConfidence");
        if (confObj instanceof BigDecimal bd) {
            diagnosisConfidence = bd.doubleValue();
        } else if (confObj instanceof Number num) {
            diagnosisConfidence = num.doubleValue();
        }

        // 提取知识引用
        Object citationsObj = faultCase.get("citations");
        List<Map<String, Object>> citationsList = (citationsObj instanceof List<?> list) 
                ? (List<Map<String, Object>>) list 
                : Collections.emptyList();
        List<CitationJson> citations = extractCitations(citationsList);

        // 提取 UUID
        UUID faultCaseId = parseUUID(faultCase.get("id"));
        UUID equipmentId = parseUUID(faultCase.get("equipmentId"));

        // 计算计划时间
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime plannedStart = now.plusMinutes(15); // 15分钟后开始
        LocalDateTime plannedEnd = plannedStart.plusHours(2); // 预计2小时

        return WorkOrderEntity.builder()
                .workspaceId(workspaceId)
                .orderNumber(WorkOrderEntity.generateOrderNumber())
                .faultCaseId(faultCaseId)
                .equipmentId(equipmentId)
                .description((String) faultCase.get("description"))
                .status(WorkOrderEntity.WorkOrderStatus.ASSIGNED)
                .priority(mapRiskLevelToPriority((String) faultCase.get("riskLevel")))
                .assignedTechnicianId(technician.getId())
                .assignedTechnicianName(technician.getName())
                .plannedStartTime(plannedStart)
                .plannedEndTime(plannedEnd)
                .steps(steps)
                .sopProgress(0)
                .sopTotalSteps(steps.size())
                .sopCompletedSteps(0)
                // 诊断结果字段
                .diagnosisResult((String) faultCase.get("title"))
                .diagnosisConfidence(diagnosisConfidence)
                .diagnosisExplanation((String) faultCase.get("diagnosisExplanation"))
                .citations(citations)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    private UUID parseUUID(Object obj) {
        if (obj == null) return null;
        if (obj instanceof UUID uuid) return uuid;
        try {
            return UUID.fromString(obj.toString());
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 提取 SOP 步骤
     */
    @SuppressWarnings("unchecked")
    private List<StepJson> extractSopSteps(List<Map<String, Object>> sopSteps) {
        if (sopSteps == null || sopSteps.isEmpty()) {
            return Collections.emptyList();
        }

        List<StepJson> steps = new ArrayList<>();
        for (int i = 0; i < sopSteps.size(); i++) {
            Map<String, Object> stepMap = sopSteps.get(i);
            StepJson step = StepJson.builder()
                    .sequence(i + 1)
                    .description(getStringValue(stepMap, "text", "action", "description"))
                    .completed(getBoolValue(stepMap, "done", "completed"))
                    .detail(getStringValue(stepMap, "detail"))
                    .expectedResult(getStringValue(stepMap, "expectedResult", "expected_result"))
                    .verificationMethod(getStringValue(stepMap, "verificationMethod", "verification_method"))
                    .estimatedMinutes(getIntegerValue(stepMap, "estimatedMinutes", "estimated_minutes"))
                    .mandatory(getBoolValue(stepMap, "mandatory"))
                    .weight(getDoubleValue(stepMap, "weight"))
                    .source(getStringValue(stepMap, "source"))
                    .toolsRequired(extractToolsRequired(stepMap))
                    .build();
            steps.add(step);
        }
        return steps;
    }

    @SuppressWarnings("unchecked")
    private List<String> extractToolsRequired(Map<String, Object> stepMap) {
        Object tools = stepMap.get("toolsRequired");
        if (tools == null) tools = stepMap.get("toolsRequired");
        if (tools instanceof List<?> list) {
            return list.stream().map(Object::toString).collect(Collectors.toList());
        }
        return null;
    }

    private Integer getIntegerValue(Map<?, ?> map, String... keys) {
        for (String key : keys) {
            Object value = map.get(key);
            if (value instanceof Number num) {
                return num.intValue();
            }
        }
        return null;
    }

    /**
     * 提取知识引用
     */
    @SuppressWarnings("unchecked")
    private List<CitationJson> extractCitations(List<Map<String, Object>> citationsList) {
        if (citationsList == null || citationsList.isEmpty()) {
            return Collections.emptyList();
        }

        List<CitationJson> citations = new ArrayList<>();
        for (Map<String, Object> citMap : citationsList) {
            CitationJson citation = CitationJson.builder()
                    .type(getStringValue(citMap, "sourceType", "type"))
                    .source(getStringValue(citMap, "title", "source"))
                    .excerpt(getStringValue(citMap, "content", "excerpt"))
                    .similarity(getDoubleValue(citMap, "score", "similarity"))
                    .build();
            citations.add(citation);
        }
        return citations;
    }

    /**
     * 风险等级映射到优先级
     */
    private MaintenanceTask.Priority mapRiskLevelToPriority(String riskLevel) {
        if (riskLevel == null) {
            return MaintenanceTask.Priority.MEDIUM;
        }
        return switch (riskLevel.toUpperCase()) {
            case "HIGH", "CRITICAL" -> MaintenanceTask.Priority.HIGH;
            case "LOW" -> MaintenanceTask.Priority.LOW;
            default -> MaintenanceTask.Priority.MEDIUM;
        };
    }

    private String getStringValue(Map<?, ?> map, String... keys) {
        for (String key : keys) {
            Object value = map.get(key);
            if (value != null) {
                return value.toString();
            }
        }
        return null;
    }

    private boolean getBoolValue(Map<?, ?> map, String... keys) {
        for (String key : keys) {
            Object value = map.get(key);
            if (value instanceof Boolean bool) {
                return bool;
            }
        }
        return false;
    }

    private Double getDoubleValue(Map<?, ?> map, String... keys) {
        for (String key : keys) {
            Object value = map.get(key);
            if (value instanceof Number num) {
                return num.doubleValue();
            }
        }
        return null;
    }

    /**
     * 工单完成时的回调
     */
    @Transactional
    public void onWorkOrderCompleted(UUID workspaceId, UUID workOrderId, String operatorId) {
        WorkOrderEntity workOrder = workOrderRepository.findById(workOrderId)
                .orElseThrow(() -> new IllegalArgumentException("工单不存在: " + workOrderId));

        // 更新故障案例状态
        if (workOrder.getFaultCaseId() != null) {
            faultCaseClient.onWorkOrderCompleted(workOrder.getFaultCaseId(), workspaceId, operatorId);
            log.info("[Dispatch] Updated fault case status to TO_VERIFY: faultCaseId={}", workOrder.getFaultCaseId());
        }

        // 更新技术人员状态为 AVAILABLE
        if (workOrder.getAssignedTechnicianId() != null) {
            Optional<TechnicianEntity> technician = technicianRepository.findById(workOrder.getAssignedTechnicianId());
            if (technician.isPresent()) {
                TechnicianEntity t = technician.get();
                // 检查是否还有其他进行中的工单
                boolean hasOtherActiveWorkOrders = workOrderRepository.existsByAssignedTechnicianIdAndStatusIn(
                        t.getId(), 
                        List.of(WorkOrderEntity.WorkOrderStatus.ASSIGNED, 
                                WorkOrderEntity.WorkOrderStatus.IN_PROGRESS));

                if (!hasOtherActiveWorkOrders) {
                    t.setStatus(WorkStatus.AVAILABLE);
                    t.setCurrentTaskId(null);
                    technicianRepository.save(t);
                    log.info("[Dispatch] Updated technician status to AVAILABLE: {}", t.getName());
                }
            }
        }
    }
}
