package com.llmops.knowledge.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.Map;

@FeignClient(name = "workflow-service", url = "${workflow.service.url:http://localhost:8085}")
public interface WorkflowServiceClient {

    /**
     * 根据 faultType + severity 匹配故障工作流模板
     * 请求体：{ workspaceId, faultType, severity }
     * 返回体：{ id, name, autoTrigger, faultType, severity }
     */
    @PostMapping("/fault-workflow-templates/match")
    Map<String, Object> matchTemplate(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestBody Map<String, Object> request);

    /**
     * 根据模板 ID 触发工作流执行
     * 请求体：{ templateId, workspaceId, variables: { faultCaseId, equipmentId, ... } }
     * 返回体：{ executionId, status }
     */
    @PostMapping("/fault-workflow-templates/execute")
    Map<String, Object> executeWorkflow(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestBody Map<String, Object> request);

    /**
     * 查询工作流执行状态
     * 返回体：{ executionId, status, currentNode, progress, canRollback }
     */
    @GetMapping("/workflows/executions/{executionId}")
    Map<String, Object> getExecutionStatus(@PathVariable("executionId") String executionId);
}

