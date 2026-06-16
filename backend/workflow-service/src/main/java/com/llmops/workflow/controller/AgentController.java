package com.llmops.workflow.controller;

import com.llmops.common.result.Result;
import com.llmops.workflow.agent.dto.AgentExecuteRequestDTO;
import com.llmops.workflow.agent.dto.AgentExecuteResultDTO;
import com.llmops.workflow.agent.service.AgentExecutionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Agent控制器
 */
@RestController
@RequestMapping("/api/v1/agent")
@RequiredArgsConstructor
public class AgentController {

    private final AgentExecutionService agentExecutionService;

    /**
     * 执行Agent任务
     */
    @PostMapping("/execute")
    public Result<AgentExecuteResultDTO> execute(
            @RequestBody AgentExecuteRequestDTO request) {
        UUID sessionId = UUID.randomUUID();
        return Result.success(agentExecutionService.execute(request, sessionId));
    }

    /**
     * 继续Agent会话（使用已有sessionId）
     */
    @PostMapping("/execute/{sessionId}")
    public Result<AgentExecuteResultDTO> executeWithSession(
            @PathVariable String sessionId,
            @RequestBody AgentExecuteRequestDTO request) {
        return Result.success(agentExecutionService.execute(request, UUID.fromString(sessionId)));
    }

    /**
     * 清除Agent会话记忆
     */
    @DeleteMapping("/session/{sessionId}")
    public Result<Void> clearSession(@PathVariable String sessionId) {
        agentExecutionService.clearSession(UUID.fromString(sessionId));
        return Result.success();
    }
}
