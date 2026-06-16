package com.llmops.workflow.engine.node;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.workflow.dto.HumanApprovalDTO;
import com.llmops.workflow.dto.WorkflowNode;
import com.llmops.workflow.entity.HumanApproval;
import com.llmops.workflow.entity.WorkflowExecution;
import com.llmops.workflow.engine.ExecutionContext;
import com.llmops.workflow.engine.NodeExecutionResult;
import com.llmops.workflow.engine.NodeExecutor;
import com.llmops.workflow.repository.WorkflowExecutionRepository;
import com.llmops.workflow.service.HumanApprovalService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 人工审批节点执行器
 * 
 * 该节点会暂停工作流执行，等待人工审批后继续
 * 支持三种审批类型：
 * - approval: 简单审批确认
 * - form: 表单填写
 * - choice: 选择分支
 */
@Slf4j
@Component
public class HumanApprovalNodeExecutor implements NodeExecutor {

    private final HumanApprovalService approvalService;
    private final WorkflowExecutionRepository executionRepository;
    private final ObjectMapper objectMapper;

    public HumanApprovalNodeExecutor(
            HumanApprovalService approvalService,
            WorkflowExecutionRepository executionRepository,
            ObjectMapper objectMapper) {
        this.approvalService = approvalService;
        this.executionRepository = executionRepository;
        this.objectMapper = objectMapper;
    }

    public static final String NODE_TYPE = "human_approval";

    @Override
    public String getNodeType() {
        return NODE_TYPE;
    }

    @Override
    public NodeExecutionResult execute(WorkflowNode node, ExecutionContext context) {
        log.info("执行人工审批节点: nodeId={}, executionId={}", node.getId(), context.getExecutionId());

        // 检查是否已有审批记录（可能是恢复执行）
        // 先查找该节点的最新审批记录（不管状态）
        HumanApproval existingApproval = approvalService.getApprovalByExecutionAndNode(
                context.getExecutionId(), node.getId());
        if (existingApproval != null) {
            // 已有审批记录，检查审批状态
            return handleExistingApproval(existingApproval, context);
        }

        // 创建新的审批请求
        HumanApprovalDTO approvalDTO = createApprovalRequest(node, context);
        HumanApproval approval = approvalService.createApproval(approvalDTO);

        log.info("创建人工审批请求: approvalId={}", approval.getId());

        // 返回暂停状态，等待人工审批
        return NodeExecutionResult.builder()
                .success(false)  // 标记为未完成
                .status("waiting_approval")  // 特殊状态：等待审批
                .errorMessage("工作流暂停，等待人工审批")
                .outputs(Map.of(
                        "approvalId", approval.getId(),
                        "status", "waiting_approval",
                        "approvalType", approval.getApprovalType(),
                        "title", approval.getTitle() != null ? approval.getTitle() : "",
                        "description", approval.getDescription() != null ? approval.getDescription() : ""
                ))
                .build();
    }

    /**
     * 处理已存在的审批记录
     */
    private NodeExecutionResult handleExistingApproval(HumanApproval approval, ExecutionContext context) {
        String status = approval.getStatus();
        log.info("处理已存在的审批记录: approvalId={}, status={}", approval.getId(), status);

        switch (status) {
            case "approved":
                // 审批通过，继续执行
                return buildApprovedResult(approval, context);
            case "rejected":
                // 审批拒绝
                return NodeExecutionResult.builder()
                        .success(false)
                        .errorMessage("审批被拒绝: " + (approval.getComment() != null ? approval.getComment() : ""))
                        .outputs(Map.of(
                                "status", "rejected",
                                "comment", approval.getComment() != null ? approval.getComment() : ""
                        ))
                        .build();
            case "edited":
                // 编辑后继续
                return buildEditedResult(approval, context);
            case "pending":
                // 仍在等待，返回暂停状态
                return NodeExecutionResult.builder()
                        .success(false)
                        .status("waiting_approval")
                        .errorMessage("工作流暂停，等待人工审批")
                        .outputs(Map.of(
                                "approvalId", approval.getId(),
                                "status", "waiting_approval"
                        ))
                        .build();
            default:
                return NodeExecutionResult.builder()
                        .success(false)
                        .errorMessage("未知的审批状态: " + status)
                        .build();
        }
    }

    /**
     * 构建审批通过的结果
     */
    private NodeExecutionResult buildApprovedResult(HumanApproval approval, ExecutionContext context) {
        Map<String, Object> outputs = new HashMap<>();
        outputs.put("status", "approved");
        outputs.put("approverId", approval.getApproverId() != null ? approval.getApproverId().toString() : "");
        outputs.put("approverName", approval.getApproverName() != null ? approval.getApproverName() : "");
        outputs.put("approvedAt", approval.getApprovedAt() != null ? approval.getApprovedAt().toString() : "");
        
        if (approval.getComment() != null) {
            outputs.put("comment", approval.getComment());
        }
        
        // 从 pendingData 中提取上游节点的输出数据
        String upstreamOutput = null;
        if (approval.getPendingData() != null) {
            try {
                Map<String, Object> pendingData = objectMapper.readValue(
                        approval.getPendingData(),
                        new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {}
                );
                // 提取 contextOutputs（包含上游节点的输出）
                if (pendingData.get("contextOutputs") != null) {
                    Map<String, Object> contextOutputs = (Map<String, Object>) pendingData.get("contextOutputs");
                    // 把上游的 output 作为自己的 output（这是 SQL 语句）
                    if (contextOutputs.get("output") != null) {
                        upstreamOutput = String.valueOf(contextOutputs.get("output"));
                        outputs.put("output", upstreamOutput);
                        log.info("传递上游输出到 output 字段: {}", upstreamOutput != null ? upstreamOutput.substring(0, Math.min(50, upstreamOutput.length())) + "..." : "null");
                    }
                    outputs.put("contextOutputs", contextOutputs);
                }
            } catch (JsonProcessingException e) {
                log.error("解析待审批数据失败", e);
            }
        }
        
        // 如果有修改的数据，加入输出（优先级高于原始数据）
        if (approval.getResultData() != null) {
            try {
                Map<String, Object> resultData = objectMapper.readValue(
                        approval.getResultData(),
                        new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {}
                );
                outputs.put("modifiedData", resultData);
                outputs.putAll(resultData);  // 将修改的数据合并到输出
            } catch (JsonProcessingException e) {
                log.error("解析审批结果数据失败", e);
            }
        }

        log.info("审批通过输出: {}", outputs.keySet());
        return NodeExecutionResult.builder()
                .success(true)
                .outputs(outputs)
                .build();
    }

    /**
     * 构建编辑后继续的结果
     */
    private NodeExecutionResult buildEditedResult(HumanApproval approval, ExecutionContext context) {
        Map<String, Object> outputs = new HashMap<>();
        outputs.put("status", "edited");
        outputs.put("approverId", approval.getApproverId() != null ? approval.getApproverId().toString() : "");
        outputs.put("approverName", approval.getApproverName() != null ? approval.getApproverName() : "");
        outputs.put("approvedAt", approval.getApprovedAt() != null ? approval.getApprovedAt().toString() : "");

        if (approval.getResultData() != null) {
            try {
                Map<String, Object> editedData = objectMapper.readValue(
                        approval.getResultData(),
                        new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {}
                );
                outputs.put("editedData", editedData);
                outputs.putAll(editedData);  // 将编辑的数据合并到输出
            } catch (JsonProcessingException e) {
                log.error("解析编辑数据失败", e);
            }
        }

        if (approval.getComment() != null) {
            outputs.put("comment", approval.getComment());
        }

        return NodeExecutionResult.builder()
                .success(true)
                .outputs(outputs)
                .build();
    }

    /**
     * 创建审批请求
     */
    private HumanApprovalDTO createApprovalRequest(WorkflowNode node, ExecutionContext context) {
        HumanApprovalDTO dto = new HumanApprovalDTO();
        
        // 获取工作流执行记录
        WorkflowExecution execution = executionRepository.findById(context.getExecutionId())
                .orElseThrow(() -> new RuntimeException("执行记录不存在"));
        
        dto.setExecutionId(context.getExecutionId());
        dto.setWorkflowId(execution.getWorkflowId());
        dto.setNodeId(node.getId());
        dto.setNodeName(node.getName());

        // 从节点配置中获取审批设置
        Map<String, Object> nodeData = node.getData();
        if (nodeData != null) {
            // 审批类型
            dto.setApprovalType((String) nodeData.getOrDefault("approvalType", "approval"));
            
            // 审批标题
            String title = (String) nodeData.get("title");
            if (title == null || title.isEmpty()) {
                title = "请审批: " + (node.getName() != null ? node.getName() : node.getId());
            }
            dto.setTitle(title);
            
            // 审批描述
            dto.setDescription((String) nodeData.get("description"));
            
            // 超时设置
            if (nodeData.get("timeoutMinutes") != null) {
                dto.setTimeoutMinutes(((Number) nodeData.get("timeoutMinutes")).intValue());
            }
            dto.setTimeoutAction((String) nodeData.get("timeoutAction"));
            
            // 构建待审批数据
            Map<String, Object> pendingData = buildPendingData(nodeData, context);
            dto.setPendingData(pendingData);
        }

        return dto;
    }

    /**
     * 构建待审批数据
     */
    private Map<String, Object> buildPendingData(Map<String, Object> nodeData, ExecutionContext context) {
        Map<String, Object> pendingData = new HashMap<>();
        
        // 添加当前上下文变量
        pendingData.put("contextInputs", context.getInputs());
        pendingData.put("contextOutputs", context.getOutputs());
        
        // 添加节点配置中的字段定义（用于表单类型）
        if (nodeData.get("fields") != null) {
            pendingData.put("fields", nodeData.get("fields"));
        }
        
        // 添加选择选项（用于选择类型）
        if (nodeData.get("options") != null) {
            pendingData.put("options", nodeData.get("options"));
        }
        
        // 添加自定义数据
        if (nodeData.get("pendingData") != null) {
            pendingData.put("customData", nodeData.get("pendingData"));
        }

        return pendingData;
    }
}
