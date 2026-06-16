package com.llmops.workflow.service;

import com.llmops.workflow.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 工作流服务接口
 */
public interface WorkflowService {

    /**
     * 创建工作流
     */
    WorkflowDTO createWorkflow(CreateWorkflowRequest request, UUID userId);

    /**
     * 更新工作流
     */
    WorkflowDTO updateWorkflow(UUID workflowId, UpdateWorkflowRequest request, UUID userId);

    /**
     * 删除工作流
     */
    void deleteWorkflow(UUID workflowId);

    /**
     * 获取工作流详情
     */
    WorkflowDTO getWorkflow(UUID workflowId);

    /**
     * 获取工作流列表
     */
    Page<WorkflowDTO> listWorkflows(UUID workspaceId, String status, String keyword, Pageable pageable);

    /**
     * 更新工作流定义
     */
    WorkflowDTO updateWorkflowDefinition(UUID workflowId, WorkflowDefinition definition, UUID userId);

    /**
     * 发布工作流
     */
    WorkflowDTO publishWorkflow(UUID workflowId, UUID userId);

    /**
     * 取消发布工作流
     */
    WorkflowDTO unpublishWorkflow(UUID workflowId, UUID userId);

    /**
     * 执行工作流
     */
    WorkflowExecutionDTO executeWorkflow(UUID workflowId, Map<String, Object> inputs, UUID userId);

    /**
     * 获取工作流执行记录
     */
    Page<WorkflowExecutionDTO> listWorkflowExecutions(UUID workflowId, Pageable pageable);

    /**
     * 获取执行详情
     */
    WorkflowExecutionDTO getExecutionDetail(UUID executionId);

    /**
     * 获取执行日志
     */
    List<WorkflowExecutionLogDTO> getExecutionLogs(UUID executionId);

    /**
     * 获取节点执行日志
     */
    List<WorkflowExecutionLogDTO> getNodeExecutionLogs(UUID executionId, String nodeId);
}