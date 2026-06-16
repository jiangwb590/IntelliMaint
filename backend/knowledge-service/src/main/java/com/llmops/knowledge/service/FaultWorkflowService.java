package com.llmops.knowledge.service;

import com.llmops.knowledge.client.WorkflowServiceClient;
import com.llmops.knowledge.dto.WorkflowExecutionResultDTO;
import com.llmops.knowledge.entity.FaultCase;
import com.llmops.knowledge.repository.FaultCaseRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class FaultWorkflowService {

    private final WorkflowServiceClient workflowServiceClient;
    private final FaultCaseRepository faultCaseRepository;
    private final TransactionTemplate transactionTemplate;
    private final EntityManager entityManager;

    /**
     * 根据故障类型和严重程度匹配工作流模板，若 autoTrigger=true 则自动启动工作流。
     * 将返回的 executionId 回写到 fault_case.workflow_execution_id。
     * 异常时降级处理：仅记录日志，不向上抛出，不影响建案主流程。
     */
    public void triggerWorkflow(UUID workspaceId, UUID faultCaseId, String faultType, String severity) {
        try {
            String wsIdStr = workspaceId != null ? workspaceId.toString() : null;

            Map<String, Object> matchRequest = new HashMap<>();
            matchRequest.put("faultType", faultType);
            matchRequest.put("severity", severity);

            Map<String, Object> response = workflowServiceClient.matchTemplate(wsIdStr, matchRequest);
            if (response == null || response.isEmpty()) {
                log.info("No workflow template matched for faultCaseId={}, faultType={}, severity={}",
                        faultCaseId, faultType, severity);
                return;
            }

            // 解包 Result 结构：{ code: 200, data: {...} }
            @SuppressWarnings("unchecked")
            Map<String, Object> template = (Map<String, Object>) response.get("data");
            if (template == null || template.isEmpty()) {
                log.info("No template data in response for faultCaseId={}", faultCaseId);
                return;
            }

            Object autoTriggerVal = template.get("autoTrigger");
            boolean autoTrigger = Boolean.TRUE.equals(autoTriggerVal);
            if (!autoTrigger) {
                log.info("Matched template {} does not have autoTrigger=true, skip execution for faultCaseId={}",
                        template.get("id"), faultCaseId);
                return;
            }

            String templateId = String.valueOf(template.get("id"));

            // 只读取必要字段，避免加载整个实体导致并发更新问题
            FaultCase faultCase = faultCaseRepository.findById(faultCaseId)
                    .orElseThrow(() -> new RuntimeException("FaultCase not found: " + faultCaseId));

            // 重要：立即将实体从持久化上下文中分离，避免 JPA 在事务结束时同步导致覆盖诊断结果
            entityManager.detach(faultCase);

            Map<String, Object> variables = new HashMap<>();
            variables.put("faultCaseId", faultCaseId.toString());
            variables.put("workspaceId", faultCase.getWorkspaceId().toString());
            variables.put("equipmentId", faultCase.getEquipmentId() != null ? faultCase.getEquipmentId().toString() : null);
            variables.put("faultTitle", faultCase.getTitle());
            variables.put("faultDescription", faultCase.getDescription());
            variables.put("faultType", faultType);
            variables.put("severity", faultCase.getRiskLevel() != null ? faultCase.getRiskLevel() : "MEDIUM");

            Map<String, Object> executeRequest = new HashMap<>();
            executeRequest.put("templateId", templateId);
            executeRequest.put("variables", variables);

            Map<String, Object> execResponse = workflowServiceClient.executeWorkflow(wsIdStr, executeRequest);
            if (execResponse == null) {
                log.warn("Workflow execution returned null for faultCaseId={}", faultCaseId);
                return;
            }

            // 解包执行结果
            @SuppressWarnings("unchecked")
            Map<String, Object> result = (Map<String, Object>) execResponse.get("data");
            if (result == null || result.get("executionId") == null) {
                log.warn("Workflow execution returned empty executionId for faultCaseId={}", faultCaseId);
                return;
            }

            String executionIdStr = String.valueOf(result.get("executionId"));
            UUID executionId = UUID.fromString(executionIdStr);

            // 使用 TransactionTemplate 在新事务中更新，避免并发覆盖诊断结果
            final UUID finalFaultCaseId = faultCaseId;
            final UUID finalExecutionId = executionId;
            transactionTemplate.executeWithoutResult(status -> {
                faultCaseRepository.updateWorkflowExecutionId(finalFaultCaseId, finalExecutionId);
            });
            log.info("Workflow triggered: faultCaseId={}, executionId={}", faultCaseId, executionId);

        } catch (Exception e) {
            log.warn("Failed to trigger workflow for faultCaseId={}, degrading gracefully. Reason: {}",
                    faultCaseId, e.getMessage(), e);
        }
    }

    /**
     * 查询指定故障案例关联的工作流执行状态。
     * 从 fault_case 读取 workflowExecutionId，再调用 workflow-service 查询详情。
     */
    public WorkflowExecutionResultDTO getWorkflowStatus(UUID faultCaseId) {
        FaultCase faultCase = faultCaseRepository.findById(faultCaseId)
                .orElseThrow(() -> new IllegalArgumentException("fault case not found: " + faultCaseId));

        UUID executionId = faultCase.getWorkflowExecutionId();
        if (executionId == null) {
            WorkflowExecutionResultDTO dto = new WorkflowExecutionResultDTO();
            dto.setStatus("NOT_TRIGGERED");
            dto.setProgress(0);
            dto.setCanRollback(false);
            return dto;
        }

        try {
            Map<String, Object> raw = workflowServiceClient.getExecutionStatus(executionId.toString());
            return mapToResultDTO(executionId, raw);
        } catch (Exception e) {
            log.warn("Failed to query workflow status for executionId={}, faultCaseId={}. Reason: {}",
                    executionId, faultCaseId, e.getMessage(), e);
            WorkflowExecutionResultDTO dto = new WorkflowExecutionResultDTO();
            dto.setExecutionId(executionId);
            dto.setStatus("UNKNOWN");
            dto.setProgress(0);
            dto.setCanRollback(false);
            return dto;
        }
    }

    private WorkflowExecutionResultDTO mapToResultDTO(UUID executionId, Map<String, Object> raw) {
        WorkflowExecutionResultDTO dto = new WorkflowExecutionResultDTO();
        dto.setExecutionId(executionId);

        if (raw == null) {
            dto.setStatus("UNKNOWN");
            dto.setProgress(0);
            dto.setCanRollback(false);
            return dto;
        }

        // 解包 Result 结构：{ code: 200, data: {...} }
        @SuppressWarnings("unchecked")
        Map<String, Object> data = raw.containsKey("data") && raw.get("data") instanceof Map
                ? (Map<String, Object>) raw.get("data")
                : raw;

        if (data == null) {
            dto.setStatus("UNKNOWN");
            dto.setProgress(0);
            dto.setCanRollback(false);
            return dto;
        }

        dto.setStatus(data.get("status") != null ? String.valueOf(data.get("status")) : "UNKNOWN");
        dto.setCurrentNode(data.get("currentNode") != null ? String.valueOf(data.get("currentNode")) : null);
        dto.setCanRollback(Boolean.TRUE.equals(data.get("canRollback")));

        Object progressVal = data.get("progress");
        if (progressVal instanceof Number num) {
            dto.setProgress(num.intValue());
        } else if (progressVal != null) {
            try {
                dto.setProgress(Integer.parseInt(String.valueOf(progressVal)));
            } catch (NumberFormatException ignored) {
                dto.setProgress(0);
            }
        } else {
            dto.setProgress(0);
        }

        // 映射 checkpoints
        if (data.get("checkpoints") instanceof java.util.List) {
            dto.setCheckpoints((java.util.List<?>) data.get("checkpoints"));
        }

        return dto;
    }
}
