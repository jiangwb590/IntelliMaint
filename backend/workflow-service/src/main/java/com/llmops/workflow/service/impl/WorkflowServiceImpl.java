package com.llmops.workflow.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.common.exception.BusinessException;
import com.llmops.workflow.dto.*;
import com.llmops.workflow.entity.Workflow;
import com.llmops.workflow.entity.WorkflowExecution;
import com.llmops.workflow.entity.WorkflowExecutionLog;
import com.llmops.workflow.engine.WorkflowEngine;
import com.llmops.workflow.repository.WorkflowExecutionLogRepository;
import com.llmops.workflow.repository.WorkflowExecutionRepository;
import com.llmops.workflow.repository.WorkflowRepository;
import com.llmops.workflow.service.WorkflowService;
import com.llmops.workflow.service.WorkflowVersionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 工作流服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowServiceImpl implements WorkflowService {

    private final WorkflowRepository workflowRepository;
    private final WorkflowExecutionRepository executionRepository;
    private final WorkflowExecutionLogRepository executionLogRepository;
    private final WorkflowEngine workflowEngine;
    private final ObjectMapper objectMapper;
    private final WorkflowVersionService versionService;

    @Override
    @Transactional
    public WorkflowDTO createWorkflow(CreateWorkflowRequest request, UUID userId) {
        // 检查英文名称是否已存在
        if (workflowRepository.existsByNameEnAndWorkspaceId(request.getNameEn(), 
                request.getWorkspaceId() != null ? UUID.fromString(request.getWorkspaceId()) : null)) {
            throw new BusinessException("英文名称已存在");
        }

        // 如果 nameEn 为空，自动生成
        String nameEn = request.getNameEn();
        if (nameEn == null || nameEn.isEmpty()) {
            nameEn = request.getName().toLowerCase()
                    .replaceAll("[^\\w\\s-]", "")
                    .replaceAll("\\s+", "-")
                    .replaceAll("-+", "-")
                    .replaceAll("^-|-$", "");
            if (nameEn.isEmpty()) {
                nameEn = "workflow";
            }
            nameEn = nameEn + "-" + System.currentTimeMillis();
        }

        Workflow workflow = new Workflow();
        // 如果请求中提供了 workspaceId，使用它；否则使用默认 workspaceId
        UUID actualWorkspaceId = request.getWorkspaceId() != null ? 
                UUID.fromString(request.getWorkspaceId()) : 
                UUID.fromString("00000000-0000-0000-0000-000000000001");
        
        log.info("创建工作流，使用 workspaceId: {}", actualWorkspaceId);
        
        workflow.setWorkspaceId(actualWorkspaceId);
        workflow.setName(request.getName());
        workflow.setNameEn(nameEn);
        workflow.setDescription(request.getDescription());
        workflow.setIconUrl(request.getIconUrl());
        workflow.setStatus("draft");
        workflow.setCreatedBy(userId);
        workflow.setUpdatedBy(userId);

        // 如果请求中携带了 definition（从模板创建），直接写入
        if (request.getDefinition() != null) {
            try {
                String definitionJson = objectMapper.writeValueAsString(request.getDefinition());
                workflow.setDefinition(definitionJson);
                // 统计节点数
                WorkflowDefinition def = objectMapper.readValue(definitionJson, WorkflowDefinition.class);
                workflow.setNodeCount(def.getNodes() != null ? def.getNodes().size() : 0);
            } catch (JsonProcessingException e) {
                log.warn("解析模板 definition 失败，创建空工作流", e);
                workflow.setNodeCount(0);
            }
        } else {
            workflow.setNodeCount(0);
        }

        workflow = workflowRepository.save(workflow);
        return convertToDTO(workflow);
    }

    @Override
    @Transactional
    public WorkflowDTO updateWorkflow(UUID workflowId, UpdateWorkflowRequest request, UUID userId) {
        Workflow workflow = workflowRepository.findById(workflowId)
                .orElseThrow(() -> new BusinessException("工作流不存在"));

        if (request.getName() != null) {
            workflow.setName(request.getName());
        }
        if (request.getDescription() != null) {
            workflow.setDescription(request.getDescription());
        }
        if (request.getIconUrl() != null) {
            workflow.setIconUrl(request.getIconUrl());
        }
        
        // 更新工作流定义
        if (request.getDefinition() != null) {
            try {
                workflow.setDefinition(objectMapper.writeValueAsString(request.getDefinition()));
            } catch (JsonProcessingException e) {
                log.error("序列化工作流定义失败", e);
                throw new BusinessException("工作流定义格式错误");
            }
        }
        
        workflow.setUpdatedBy(userId);
        workflow.setUpdatedAt(LocalDateTime.now());

        workflow = workflowRepository.save(workflow);
        return convertToDTO(workflow);
    }

    @Override
    @Transactional
    public void deleteWorkflow(UUID workflowId) {
        Workflow workflow = workflowRepository.findById(workflowId)
                .orElseThrow(() -> new BusinessException("工作流不存在"));
        workflowRepository.delete(workflow);
    }

    @Override
    public WorkflowDTO getWorkflow(UUID workflowId) {
        Workflow workflow = workflowRepository.findById(workflowId)
                .orElseThrow(() -> new BusinessException("工作流不存在"));
        return convertToDTO(workflow);
    }

    @Override
    public Page<WorkflowDTO> listWorkflows(UUID workspaceId, String status, String keyword, Pageable pageable) {
        Page<Workflow> workflows;
        
        if (keyword != null && !keyword.isEmpty()) {
            workflows = workflowRepository.searchByWorkspaceIdAndKeyword(workspaceId, keyword, pageable);
        } else if (status != null && !status.isEmpty()) {
            workflows = workflowRepository.findByWorkspaceIdAndStatus(workspaceId, status, pageable);
        } else {
            workflows = workflowRepository.findByWorkspaceId(workspaceId, pageable);
        }
        
        // 如果指定 workspace 下没有工作流，同时返回默认 workspace 下的工作流
        if (workspaceId != null && workflows.isEmpty()) {
            UUID defaultWorkspaceId = UUID.fromString("00000000-0000-0000-0000-000000000001");
            Page<Workflow> defaultWorkflows = workflowRepository.findByWorkspaceId(defaultWorkspaceId, pageable);
            
            if (!defaultWorkflows.isEmpty()) {
                // 合并结果
                List<Workflow> combined = new java.util.ArrayList<>(defaultWorkflows.getContent());
                workflows = new org.springframework.data.domain.PageImpl<>(
                    combined,
                    pageable,
                    combined.size()
                );
            }
        }
        
        return workflows.map(this::convertToDTO);
    }

    @Override
    @Transactional
    public WorkflowDTO updateWorkflowDefinition(UUID workflowId, WorkflowDefinition definition, UUID userId) {
        Workflow workflow = workflowRepository.findById(workflowId)
                .orElseThrow(() -> new BusinessException("工作流不存在"));

        try {
            String definitionJson = objectMapper.writeValueAsString(definition);
            workflow.setDefinition(definitionJson);
            workflow.setNodeCount(definition.getNodes() != null ? definition.getNodes().size() : 0);
            workflow.setUpdatedBy(userId);
            workflow = workflowRepository.save(workflow);
            return convertToDTO(workflow);
        } catch (JsonProcessingException e) {
            log.error("序列化工作流定义失败", e);
            throw new BusinessException("工作流定义格式错误");
        }
    }

    @Override
    @Transactional
    public WorkflowDTO publishWorkflow(UUID workflowId, UUID userId) {
        Workflow workflow = workflowRepository.findById(workflowId)
                .orElseThrow(() -> new BusinessException("工作流不存在"));
        
        if (workflow.getDefinition() == null || workflow.getDefinition().isEmpty()) {
            throw new BusinessException("工作流定义为空，无法发布");
        }
        
        workflow.setStatus("published");
        workflow.setUpdatedBy(userId);
        workflow = workflowRepository.save(workflow);
        
        // 自动创建版本
        try {
            versionService.publishVersion(workflowId, "发布版本 " + workflow.getName(), userId, "System");
        } catch (Exception e) {
            log.error("创建工作流版本失败", e);
            // 不影响发布流程
        }
        
        return convertToDTO(workflow);
    }

    @Override
    @Transactional
    public WorkflowDTO unpublishWorkflow(UUID workflowId, UUID userId) {
        Workflow workflow = workflowRepository.findById(workflowId)
                .orElseThrow(() -> new BusinessException("工作流不存在"));
        
        workflow.setStatus("draft");
        workflow.setUpdatedBy(userId);
        workflow = workflowRepository.save(workflow);
        return convertToDTO(workflow);
    }

    @Override
        @Transactional
        public WorkflowExecutionDTO executeWorkflow(UUID workflowId, Map<String, Object> inputs, UUID userId) {
            Workflow workflow = workflowRepository.findById(workflowId)
                    .orElseThrow(() -> new BusinessException("工作流不存在"));
            
            // 允许草稿状态的工作流进行测试执行
            if (!"published".equals(workflow.getStatus()) && !"draft".equals(workflow.getStatus())) {
                throw new BusinessException("工作流状态异常，无法执行");
            }
            
            // 使用工作流引擎执行
            WorkflowExecution execution = workflowEngine.execute(workflowId, inputs, userId);
            return convertExecutionToDTO(execution);
        }
    @Override
    public Page<WorkflowExecutionDTO> listWorkflowExecutions(UUID workflowId, Pageable pageable) {
        return executionRepository.findByWorkflowIdOrderByStartedAtDesc(workflowId, pageable)
                .map(this::convertExecutionToDTO);
    }

    @Override
    public WorkflowExecutionDTO getExecutionDetail(UUID executionId) {
        WorkflowExecution execution = executionRepository.findById(executionId)
                .orElseThrow(() -> new BusinessException("执行记录不存在"));
        return convertExecutionToDTO(execution);
    }

    /**
     * 转换为 DTO
     */
    private WorkflowDTO convertToDTO(Workflow workflow) {
        WorkflowDTO.WorkflowDTOBuilder builder = WorkflowDTO.builder()
                .id(workflow.getId())
                .workspaceId(workflow.getWorkspaceId())
                .name(workflow.getName())
                .nameEn(workflow.getNameEn())
                .description(workflow.getDescription())
                .iconUrl(workflow.getIconUrl())
                .status(workflow.getStatus())
                .nodeCount(workflow.getNodeCount())
                .createdAt(workflow.getCreatedAt())
                .updatedAt(workflow.getUpdatedAt())
                .createdBy(workflow.getCreatedBy())
                .updatedBy(workflow.getUpdatedBy());

        // 解析工作流定义
        if (workflow.getDefinition() != null && !workflow.getDefinition().isEmpty()) {
            try {
                WorkflowDefinition definition = objectMapper.readValue(workflow.getDefinition(), WorkflowDefinition.class);
                builder.definition(definition);
            } catch (JsonProcessingException e) {
                log.error("解析工作流定义失败", e);
            }
        }

        return builder.build();
    }

    /**
     * 转换执行记录为 DTO
     */
    @SuppressWarnings("unchecked")
    private WorkflowExecutionDTO convertExecutionToDTO(WorkflowExecution execution) {
        WorkflowExecutionDTO.WorkflowExecutionDTOBuilder builder = WorkflowExecutionDTO.builder()
                .id(execution.getId())
                .workflowId(execution.getWorkflowId())
                .status(execution.getStatus())
                .startedAt(execution.getStartedAt())
                .completedAt(execution.getCompletedAt())
                .durationMs(execution.getDurationMs())
                .errorMessage(execution.getErrorMessage())
                .triggeredBy(execution.getTriggeredBy());

        // 解析输入输出
        try {
            if (execution.getInputs() != null) {
                builder.inputs(objectMapper.readValue(execution.getInputs(), Map.class));
            }
            if (execution.getOutputs() != null) {
                builder.outputs(objectMapper.readValue(execution.getOutputs(), Map.class));
            }
            if (execution.getExecutionLog() != null) {
                builder.executionLog(objectMapper.readValue(execution.getExecutionLog(), Object.class));
            }
        } catch (JsonProcessingException e) {
            log.error("解析执行记录数据失败", e);
        }

        // 从执行日志中构建 checkpoints 和 currentNode
        try {
            List<WorkflowExecutionLog> logs = executionLogRepository
                    .findByExecutionIdOrderByCreatedAtAsc(execution.getId());

            List<Map<String, Object>> checkpoints = new java.util.ArrayList<>();
            String currentNode = null;
            for (WorkflowExecutionLog logEntry : logs) {
                Map<String, Object> cp = new java.util.LinkedHashMap<>();
                cp.put("nodeId",    logEntry.getNodeId());
                cp.put("nodeName",  logEntry.getNodeName() != null ? logEntry.getNodeName() : logEntry.getNodeId());
                cp.put("nodeType",  logEntry.getNodeType());
                cp.put("status",    logEntry.getStatus());
                cp.put("startedAt", logEntry.getStartedAt() != null ? logEntry.getStartedAt().toString() : null);
                cp.put("completedAt", logEntry.getCompletedAt() != null ? logEntry.getCompletedAt().toString() : null);
                cp.put("durationMs", logEntry.getDurationMs());
                // 节点输出
                if (logEntry.getOutputs() != null) {
                    cp.put("outputs", logEntry.getOutputs());
                    log.debug("节点 {} 有输出数据: {}", logEntry.getNodeId(), logEntry.getOutputs().keySet());
                } else {
                    log.debug("节点 {} 没有输出数据", logEntry.getNodeId());
                }
                // 节点错误信息
                if (logEntry.getErrorInfo() != null) {
                    cp.put("errorInfo", logEntry.getErrorInfo());
                }
                checkpoints.add(cp);
                if ("running".equals(logEntry.getStatus())) {
                    currentNode = logEntry.getNodeId();
                }
            }
            builder.checkpoints(checkpoints);
            builder.currentNode(currentNode);

            // 计算进度：已完成节点数 / 总节点数
            long total     = logs.size();
            long completed = logs.stream().filter(l -> "completed".equals(l.getStatus())).count();
            int progress   = total > 0 ? (int) (completed * 100 / total) : 0;
            if ("completed".equals(execution.getStatus())) progress = 100;
            builder.progress(progress);

        } catch (Exception e) {
            log.warn("构建 checkpoints 失败: {}", e.getMessage());
            builder.checkpoints(java.util.Collections.emptyList());
            builder.progress(0);
        }

        // canRollback：运行中且不在开始/结束节点
        boolean canRollback = "running".equals(execution.getStatus()) || "waiting_approval".equals(execution.getStatus());
        builder.canRollback(canRollback);

        return builder.build();
    }

    @Override
    public List<WorkflowExecutionLogDTO> getExecutionLogs(UUID executionId) {
        List<WorkflowExecutionLog> logs = executionLogRepository.findByExecutionIdOrderByCreatedAtAsc(executionId);
        return logs.stream()
                .map(this::convertLogToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<WorkflowExecutionLogDTO> getNodeExecutionLogs(UUID executionId, String nodeId) {
        List<WorkflowExecutionLog> logs = executionLogRepository.findByExecutionIdAndNodeIdOrderByCreatedAtAsc(executionId, nodeId);
        return logs.stream()
                .map(this::convertLogToDTO)
                .collect(Collectors.toList());
    }

    /**
     * 转换执行日志为 DTO
     */
    private WorkflowExecutionLogDTO convertLogToDTO(WorkflowExecutionLog log) {
        return WorkflowExecutionLogDTO.builder()
                .id(log.getId())
                .executionId(log.getExecutionId())
                .nodeId(log.getNodeId())
                .nodeType(log.getNodeType())
                .nodeName(log.getNodeName())
                .status(log.getStatus())
                .inputs(log.getInputs())
                .outputs(log.getOutputs())
                .errorInfo(log.getErrorInfo())
                .startedAt(log.getStartedAt())
                .completedAt(log.getCompletedAt())
                .durationMs(log.getDurationMs())
                .retryCount(log.getRetryCount())
                .createdAt(log.getCreatedAt())
                .build();
    }
}
