package com.llmops.workflow.controller;

import com.llmops.common.web.context.AppRequestContextHolder;
import com.llmops.common.result.Result;
import com.llmops.workflow.agent.MultiAgentOrchestrator;
import com.llmops.workflow.agent.MultiAgentOrchestrator.AgentConfig;
import com.llmops.workflow.agent.fault.FaultDiagnosisService;
import com.llmops.workflow.agent.fault.dto.DiagnosisResult;
import com.llmops.workflow.agent.fault.dto.FaultDiagnosisContext;
import com.llmops.workflow.dto.MultiAgentOrchestrationDTO;
import com.llmops.workflow.feign.KnowledgeServiceClient;
import com.llmops.workflow.service.MultiAgentOrchestrationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 多智能体编排 Controller
 * 提供编排管理和执行的 API
 */
@Slf4j
@RestController
@RequestMapping("/multi-agent")
@RequiredArgsConstructor
public class MultiAgentController {

    private final ChatModel chatModel;
    private final MultiAgentOrchestrationService orchestrationService;
    private final FaultDiagnosisService faultDiagnosisService;
    private final KnowledgeServiceClient knowledgeServiceClient;

    /**
     * 顺序执行多个 Agent
     * POST /api/v1/multi-agent/sequential
     */
    @PostMapping("/sequential")
    public Mono<Result<SequentialResult>> sequentialExecute(
            @RequestBody SequentialRequest request) {

        log.info("[MultiAgent] 顺序执行请求: agentCount={}, input={}", 
                request.getAgents().size(), truncate(request.getInput(), 50));

        MultiAgentOrchestrator orchestrator = new MultiAgentOrchestrator(chatModel, null);
        List<AgentConfig> configs = convertToAgentConfigs(request.getAgents());

        return orchestrator.sequentialExecuteWithSteps(configs, request.getInput(), UUID.randomUUID().toString())
                .map(result -> Result.success(new SequentialResult(
                        result.getFinalOutput(), 
                        request.getAgents().size(),
                        convertSteps(result.getSteps()),
                        result.getTotalDurationMs())))
                .doFinally(signal -> orchestrator.shutdown());
    }

    /**
     * 并行执行多个 Agent
     * POST /api/v1/multi-agent/parallel
     */
    @PostMapping("/parallel")
    public Mono<Result<ParallelResult>> parallelExecute(
            @RequestBody ParallelRequest request) {

        log.info("[MultiAgent] 并行执行请求: agentCount={}", request.getAgents().size());

        MultiAgentOrchestrator orchestrator = new MultiAgentOrchestrator(chatModel, null);
        List<AgentConfig> configs = convertToAgentConfigs(request.getAgents());

        return orchestrator.parallelExecuteWithSteps(configs, request.getInput(), UUID.randomUUID().toString())
                .map(result -> {
                    Map<String, String> outputs = new LinkedHashMap<>();
                    for (MultiAgentOrchestrator.ExecutionStep step : result.getSteps()) {
                        outputs.put(step.getAgentName(), step.getOutput());
                    }
                    return Result.success(new ParallelResult(
                            outputs, 
                            request.getAgents().size(),
                            convertSteps(result.getSteps()),
                            result.getTotalDurationMs()));
                })
                .doFinally(signal -> orchestrator.shutdown());
    }

    /**
     * 路由执行
     * POST /api/v1/multi-agent/routing
     */
    @PostMapping("/routing")
    public Mono<Result<RoutingResult>> routingExecute(
            @RequestBody RoutingRequest request) {

        log.info("[MultiAgent] 路由执行请求: agentCount={}", request.getAgents().size());

        MultiAgentOrchestrator orchestrator = new MultiAgentOrchestrator(chatModel, null);
        List<AgentConfig> configs = convertToAgentConfigs(request.getAgents());

        // 使用 LLM 进行路由决策
        MultiAgentOrchestrator.RoutingFunction routingFunction = (input, agents) -> {
            String agentNames = agents.stream()
                    .map(AgentConfig::getName)
                    .collect(Collectors.joining(", "));

            String routingPrompt = String.format(
                    "你需要根据用户输入选择最合适的 Agent 来处理请求。\n" +
                    "可用的 Agent 有: %s\n\n" +
                    "用户输入: %s\n\n" +
                    "请直接返回最合适的 Agent 名称，不要返回其他内容。",
                    agentNames, input
            );

            ChatResponse response = chatModel.call(new Prompt(List.of(new UserMessage(routingPrompt))));
            String selectedAgent = response.getResult().getOutput().getText().trim();
            
            // 验证返回的 Agent 名称是否有效
            for (AgentConfig agent : agents) {
                if (selectedAgent.contains(agent.getName()) || agent.getName().contains(selectedAgent)) {
                    return agent.getName();
                }
            }
            
            // 默认返回第一个 Agent
            return agents.get(0).getName();
        };

        return orchestrator.routingExecuteWithSteps(configs, request.getInput(), UUID.randomUUID().toString(), routingFunction)
                .map(result -> Result.success(new RoutingResult(
                        result.getFinalOutput(),
                        convertSteps(result.getSteps()),
                        result.getTotalDurationMs())))
                .doFinally(signal -> orchestrator.shutdown());
    }

    /**
     * 循环执行
     * POST /api/v1/multi-agent/loop
     */
    @PostMapping("/loop")
    public Mono<Result<LoopResult>> loopExecute(
            @RequestBody LoopRequest request) {

        log.info("[MultiAgent] 循环执行请求: maxIterations={}", request.getMaxIterations());

        MultiAgentOrchestrator orchestrator = new MultiAgentOrchestrator(chatModel, null);
        AgentConfig config = AgentConfig.builder()
                .name(request.getAgent().getName())
                .instruction(request.getAgent().getInstruction())
                .build();

        // 定义退出条件
        MultiAgentOrchestrator.LoopCondition exitCondition = (lastResult, iteration) -> {
            if (request.getExitKeyword() != null && lastResult.contains(request.getExitKeyword())) {
                log.info("[LoopAgent] 检测到退出关键词，结束循环: iteration={}", iteration);
                return true;
            }
            if (iteration >= request.getMaxIterations()) {
                log.info("[LoopAgent] 达到最大迭代次数，结束循环: iteration={}", iteration);
                return true;
            }
            return false;
        };

        int maxIterations = request.getMaxIterations() > 0 ? request.getMaxIterations() : 5;

        return orchestrator.loopExecuteWithSteps(config, request.getInput(), UUID.randomUUID().toString(), exitCondition, maxIterations)
                .map(result -> Result.success(new LoopResult(
                        result.getFinalOutput(), 
                        maxIterations,
                        convertSteps(result.getSteps()),
                        result.getTotalDurationMs())))
                .doFinally(signal -> orchestrator.shutdown());
    }

    /**
     * 故障诊断多智能体
     * POST /api/v1/multi-agent/diagnose
     */
    @PostMapping("/diagnose")
    public Result<DiagnosisResult> diagnose(@RequestBody DiagnoseRequest request) {
        log.info("[MultiAgent] 故障诊断请求: faultCaseId={}, severity={}", request.getFaultCaseId(), request.getSeverity());

        FaultDiagnosisContext ctx = FaultDiagnosisContext.builder()
                .faultCaseId(request.getFaultCaseId())
                .workspaceId(request.getWorkspaceId())
                .equipmentId(request.getEquipmentId())
                .equipmentModel(request.getEquipmentModel())
                .faultTitle(request.getFaultTitle())
                .faultDescription(request.getFaultDescription())
                .severity(request.getSeverity())
                .build();

        DiagnosisResult result = faultDiagnosisService.diagnose(ctx).block();
        
        // 诊断完成后，保存结果到故障案例表
        try {
            Map<String, Object> updateBody = new LinkedHashMap<>();
            updateBody.put("confidence", result.getConfidence());
            updateBody.put("explanation", result.getExplanation());
            updateBody.put("rootCause", result.getRootCause());
            updateBody.put("recommendedPath", result.getRecommendedPath());
            if (result.getCallChain() != null) {
                try {
                    updateBody.put("agentCallChain", new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(result.getCallChain()));
                } catch (Exception e) {
                    log.warn("[MultiAgent] 序列化agentCallChain失败", e);
                }
            }
            knowledgeServiceClient.updateDiagnosisResult(request.getFaultCaseId().toString(), updateBody);
            log.info("[MultiAgent] 诊断结果已保存到故障案例: faultCaseId={}", request.getFaultCaseId());
        } catch (Exception e) {
            log.error("[MultiAgent] 保存诊断结果失败: faultCaseId={}", request.getFaultCaseId(), e);
        }
        
        return Result.success(result);
    }

    public static class DiagnoseRequest {
        private UUID faultCaseId;
        private UUID workspaceId;
        private UUID equipmentId;
        private String equipmentModel;
        private String faultTitle;
        private String faultDescription;
        private String severity;

        public UUID getFaultCaseId() { return faultCaseId; }
        public void setFaultCaseId(UUID faultCaseId) { this.faultCaseId = faultCaseId; }
        public UUID getWorkspaceId() { return workspaceId; }
        public void setWorkspaceId(UUID workspaceId) { this.workspaceId = workspaceId; }
        public UUID getEquipmentId() { return equipmentId; }
        public void setEquipmentId(UUID equipmentId) { this.equipmentId = equipmentId; }
        public String getEquipmentModel() { return equipmentModel; }
        public void setEquipmentModel(String equipmentModel) { this.equipmentModel = equipmentModel; }
        public String getFaultTitle() { return faultTitle; }
        public void setFaultTitle(String faultTitle) { this.faultTitle = faultTitle; }
        public String getFaultDescription() { return faultDescription; }
        public void setFaultDescription(String faultDescription) { this.faultDescription = faultDescription; }
        public String getSeverity() { return severity; }
        public void setSeverity(String severity) { this.severity = severity; }
    }

    // ========== 辅助方法 ==========

    private List<AgentConfig> convertToAgentConfigs(List<AgentDefinition> agents) {
        return agents.stream()
                .map(a -> AgentConfig.builder()
                        .name(a.getName())
                        .instruction(a.getInstruction())
                        .build())
                .collect(Collectors.toList());
    }

    private String truncate(String str, int maxLength) {
        if (str == null) return "";
        return str.length() <= maxLength ? str : str.substring(0, maxLength) + "...";
    }

    private List<ExecutionStepDTO> convertSteps(List<MultiAgentOrchestrator.ExecutionStep> steps) {
        return steps.stream()
                .map(s -> new ExecutionStepDTO(
                        s.getAgentName(),
                        s.getInput(),
                        s.getOutput(),
                        s.getTimestamp() != null ? s.getTimestamp().toString() : null,
                        s.getDurationMs(),
                        s.getStatus(),
                        s.getErrorMessage()
                ))
                .collect(Collectors.toList());
    }

    // ========== DTO 类 ==========

    public static class ExecutionStepDTO {
        private String agentName;
        private String input;
        private String output;
        private String timestamp;
        private long durationMs;
        private String status;
        private String errorMessage;

        public ExecutionStepDTO(String agentName, String input, String output, 
                                String timestamp, long durationMs, String status, String errorMessage) {
            this.agentName = agentName;
            this.input = input;
            this.output = output;
            this.timestamp = timestamp;
            this.durationMs = durationMs;
            this.status = status;
            this.errorMessage = errorMessage;
        }

        public String getAgentName() { return agentName; }
        public String getInput() { return input; }
        public String getOutput() { return output; }
        public String getTimestamp() { return timestamp; }
        public long getDurationMs() { return durationMs; }
        public String getStatus() { return status; }
        public String getErrorMessage() { return errorMessage; }
    }

    public static class AgentDefinition {
        private String name;
        private String instruction;
        private List<String> tools;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getInstruction() { return instruction; }
        public void setInstruction(String instruction) { this.instruction = instruction; }
        public List<String> getTools() { return tools; }
        public void setTools(List<String> tools) { this.tools = tools; }
    }

    public static class SequentialRequest {
        private List<AgentDefinition> agents;
        private String input;

        public List<AgentDefinition> getAgents() { return agents; }
        public void setAgents(List<AgentDefinition> agents) { this.agents = agents; }
        public String getInput() { return input; }
        public void setInput(String input) { this.input = input; }
    }

    public static class SequentialResult {
        private String output;
        private int agentCount;
        private List<ExecutionStepDTO> steps;
        private int totalDurationMs;

        public SequentialResult(String output, int agentCount) {
            this.output = output;
            this.agentCount = agentCount;
        }

        public SequentialResult(String output, int agentCount, List<ExecutionStepDTO> steps, int totalDurationMs) {
            this.output = output;
            this.agentCount = agentCount;
            this.steps = steps;
            this.totalDurationMs = totalDurationMs;
        }

        public String getOutput() { return output; }
        public int getAgentCount() { return agentCount; }
        public List<ExecutionStepDTO> getSteps() { return steps; }
        public int getTotalDurationMs() { return totalDurationMs; }
    }

    public static class ParallelRequest {
        private List<AgentDefinition> agents;
        private String input;

        public List<AgentDefinition> getAgents() { return agents; }
        public void setAgents(List<AgentDefinition> agents) { this.agents = agents; }
        public String getInput() { return input; }
        public void setInput(String input) { this.input = input; }
    }

    public static class ParallelResult {
        private Map<String, String> outputs;
        private int agentCount;
        private List<ExecutionStepDTO> steps;
        private int totalDurationMs;

        public ParallelResult(Map<String, String> outputs, int agentCount) {
            this.outputs = outputs;
            this.agentCount = agentCount;
        }

        public ParallelResult(Map<String, String> outputs, int agentCount, List<ExecutionStepDTO> steps, int totalDurationMs) {
            this.outputs = outputs;
            this.agentCount = agentCount;
            this.steps = steps;
            this.totalDurationMs = totalDurationMs;
        }

        public Map<String, String> getOutputs() { return outputs; }
        public int getAgentCount() { return agentCount; }
        public List<ExecutionStepDTO> getSteps() { return steps; }
        public int getTotalDurationMs() { return totalDurationMs; }
    }

    public static class RoutingRequest {
        private List<AgentDefinition> agents;
        private String input;

        public List<AgentDefinition> getAgents() { return agents; }
        public void setAgents(List<AgentDefinition> agents) { this.agents = agents; }
        public String getInput() { return input; }
        public void setInput(String input) { this.input = input; }
    }

    public static class RoutingResult {
        private String output;
        private String selectedAgent;
        private List<ExecutionStepDTO> steps;
        private int totalDurationMs;

        public RoutingResult(String output) {
            this.output = output;
        }

        public RoutingResult(String output, List<ExecutionStepDTO> steps, int totalDurationMs) {
            this.output = output;
            this.steps = steps;
            this.totalDurationMs = totalDurationMs;
        }

        public String getOutput() { return output; }
        public String getSelectedAgent() { return selectedAgent; }
        public void setSelectedAgent(String selectedAgent) { this.selectedAgent = selectedAgent; }
        public List<ExecutionStepDTO> getSteps() { return steps; }
        public int getTotalDurationMs() { return totalDurationMs; }
    }

    public static class LoopRequest {
        private AgentDefinition agent;
        private String input;
        private int maxIterations;
        private String exitKeyword;

        public AgentDefinition getAgent() { return agent; }
        public void setAgent(AgentDefinition agent) { this.agent = agent; }
        public String getInput() { return input; }
        public void setInput(String input) { this.input = input; }
        public int getMaxIterations() { return maxIterations; }
        public void setMaxIterations(int maxIterations) { this.maxIterations = maxIterations; }
        public String getExitKeyword() { return exitKeyword; }
        public void setExitKeyword(String exitKeyword) { this.exitKeyword = exitKeyword; }
    }

    public static class LoopResult {
        private String output;
        private int maxIterations;
        private List<ExecutionStepDTO> steps;
        private int totalDurationMs;

        public LoopResult(String output, int maxIterations) {
            this.output = output;
            this.maxIterations = maxIterations;
        }

        public LoopResult(String output, int maxIterations, List<ExecutionStepDTO> steps, int totalDurationMs) {
            this.output = output;
            this.maxIterations = maxIterations;
            this.steps = steps;
            this.totalDurationMs = totalDurationMs;
        }

        public String getOutput() { return output; }
        public int getMaxIterations() { return maxIterations; }
        public List<ExecutionStepDTO> getSteps() { return steps; }
        public int getTotalDurationMs() { return totalDurationMs; }
    }

    // ========== 编排管理 API ==========

    /**
     * 创建编排
     */
    @PostMapping("/orchestrations")
    public Result<MultiAgentOrchestrationDTO> createOrchestration(
            @RequestBody MultiAgentOrchestrationDTO dto) {
        if (dto.getWorkspaceId() == null) {
            dto.setWorkspaceId(AppRequestContextHolder.requireWorkspaceId());
        }
        return Result.success(orchestrationService.create(dto, AppRequestContextHolder.requireUserId()));
    }

    /**
     * 更新编排
     */
    @PutMapping("/orchestrations/{id}")
    public Result<MultiAgentOrchestrationDTO> updateOrchestration(
            @PathVariable UUID id,
            @RequestBody MultiAgentOrchestrationDTO dto) {
        return Result.success(orchestrationService.update(id, dto));
    }

    /**
     * 获取编排详情
     */
    @GetMapping("/orchestrations/{id}")
    public Result<MultiAgentOrchestrationDTO> getOrchestration(@PathVariable UUID id) {
        return Result.success(orchestrationService.getById(id));
    }

    /**
     * 获取编排列表
     */
    @GetMapping("/orchestrations")
    public Result<Page<MultiAgentOrchestrationDTO>> listOrchestrations(
            @RequestParam(required = false) UUID workspaceId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        UUID effectiveWorkspaceId = workspaceId != null ? workspaceId : AppRequestContextHolder.requireWorkspaceId();
        return Result.success(orchestrationService.listByWorkspace(effectiveWorkspaceId, PageRequest.of(page, size)));
    }

    /**
     * 获取所有已发布的编排列表
     * 用于应用配置页面选择智能体编排
     */
    @GetMapping("/orchestrations/published")
    public Result<List<MultiAgentOrchestrationDTO>> listPublishedOrchestrations() {
        return Result.success(orchestrationService.listPublished());
    }

    /**
     * 删除编排
     */
    @DeleteMapping("/orchestrations/{id}")
    public Result<Void> deleteOrchestration(@PathVariable UUID id) {
        orchestrationService.delete(id);
        return Result.success();
    }

    /**
     * 发布编排
     */
    @PostMapping("/orchestrations/{id}/publish")
    public Result<MultiAgentOrchestrationDTO> publishOrchestration(
            @PathVariable UUID id,
            @RequestParam(required = false) UUID appId) {
        return Result.success(orchestrationService.publish(id, appId));
    }

    /**
     * 取消发布
     */
    @PostMapping("/orchestrations/{id}/unpublish")
    public Result<MultiAgentOrchestrationDTO> unpublishOrchestration(@PathVariable UUID id) {
        return Result.success(orchestrationService.unpublish(id));
    }

    /**
     * 执行已保存的编排
     */
    @PostMapping("/orchestrations/{id}/execute")
    public Result<ExecuteResult> executeOrchestration(
            @PathVariable UUID id,
            @RequestBody ExecuteRequest request) {
        String result = orchestrationService.execute(id, request.getInput());
        return Result.success(new ExecuteResult(result));
    }

    // ========== 公开执行 API（无需认证） ==========

    /**
     * 公开执行 API（通过发布令牌调用）
     */
    @PostMapping("/public/{token}/execute")
    public Result<ExecuteResult> publicExecute(
            @PathVariable String token,
            @RequestBody ExecuteRequest request) {
        String result = orchestrationService.executeByToken(token, request.getInput());
        return Result.success(new ExecuteResult(result));
    }

    public static class ExecuteRequest {
        private String input;
        public String getInput() { return input; }
        public void setInput(String input) { this.input = input; }
    }

    public static class ExecuteResult {
        private String output;
        public ExecuteResult(String output) { this.output = output; }
        public String getOutput() { return output; }
    }

    // ========== 内部 API（供其他服务调用） ==========

    /**
     * 内部获取编排详情 API（供 conversation-service 调用）
     */
    @GetMapping("/internal/orchestrations/{id}")
    public Result<MultiAgentOrchestrationDTO> internalGetOrchestration(@PathVariable UUID id) {
        return Result.success(orchestrationService.getById(id));
    }

    /**
     * 内部执行编排 API（供 conversation-service 调用）
     */
    @PostMapping("/internal/orchestrations/{id}/execute")
    public Result<ExecuteResult> internalExecute(
            @PathVariable UUID id,
            @RequestBody ExecuteRequest request) {
        String result = orchestrationService.execute(id, request.getInput());
        return Result.success(new ExecuteResult(result));
    }
}
