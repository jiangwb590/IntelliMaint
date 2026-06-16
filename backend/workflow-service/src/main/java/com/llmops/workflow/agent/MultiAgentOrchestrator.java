package com.llmops.workflow.agent;

import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.checkpoint.BaseCheckpointSaver;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 多智能体编排器
 * 支持顺序、并行、路由等编排模式
 */
@Slf4j
public class MultiAgentOrchestrator {

    private final ChatModel chatModel;
    private final BaseCheckpointSaver checkpointSaver;
    private final ExecutorService executorService;

    public MultiAgentOrchestrator(ChatModel chatModel, BaseCheckpointSaver checkpointSaver) {
        this.chatModel = chatModel;
        this.checkpointSaver = checkpointSaver;
        this.executorService = Executors.newFixedThreadPool(10);
    }

    /**
     * 执行步骤记录
     */
    @Data
    @AllArgsConstructor
    public static class ExecutionStep {
        private String agentName;
        private String input;
        private String output;
        private LocalDateTime timestamp;
        private long durationMs;
        private String status; // success, error
        private String errorMessage;

        public ExecutionStep(String agentName, String input) {
            this.agentName = agentName;
            this.input = input;
            this.timestamp = LocalDateTime.now();
            this.status = "running";
        }
    }

    /**
     * 执行结果（包含过程记录）
     */
    @Data
    @AllArgsConstructor
    public static class ExecutionResult {
        private String finalOutput;
        private List<ExecutionStep> steps;
        private String mode;
        private int totalDurationMs;

        public ExecutionResult() {
            this.steps = new ArrayList<>();
        }
    }

    /**
     * 顺序执行多个 Agent
     * 前一个 Agent 的输出作为后一个 Agent 的输入
     */
    public Mono<ExecutionResult> sequentialExecuteWithSteps(List<AgentConfig> agentConfigs, String initialInput, String conversationId) {
        ExecutionResult result = new ExecutionResult();
        result.setMode("sequential");
        long startTime = System.currentTimeMillis();

        return Flux.fromIterable(agentConfigs)
                .reduce(
                        Mono.just(initialInput),
                        (inputMono, config) -> inputMono.flatMap(input -> {
                            log.info("[SequentialAgent] 执行 Agent: {}", config.getName());
                            ExecutionStep step = new ExecutionStep(config.getName(), input);
                            long stepStart = System.currentTimeMillis();
                            
                            return executeAgent(config, input, conversationId)
                                    .map(output -> {
                                        step.setOutput(output);
                                        step.setDurationMs(System.currentTimeMillis() - stepStart);
                                        step.setStatus("success");
                                        step.setTimestamp(LocalDateTime.now());
                                        result.getSteps().add(step);
                                        return output;
                                    })
                                    .onErrorResume(e -> {
                                        step.setStatus("error");
                                        step.setErrorMessage(e.getMessage());
                                        step.setDurationMs(System.currentTimeMillis() - stepStart);
                                        result.getSteps().add(step);
                                        return Mono.error(e);
                                    });
                        })
                )
                .flatMap(mono -> mono)
                .map(finalOutput -> {
                    result.setFinalOutput(finalOutput);
                    result.setTotalDurationMs((int)(System.currentTimeMillis() - startTime));
                    return result;
                });
    }

    /**
     * 并行执行多个 Agent（带过程记录）
     */
    public Mono<ExecutionResult> parallelExecuteWithSteps(List<AgentConfig> agentConfigs, String input, String conversationId) {
        ExecutionResult result = new ExecutionResult();
        result.setMode("parallel");
        long startTime = System.currentTimeMillis();

        List<Mono<ExecutionStep>> futures = agentConfigs.stream()
                .map(config -> {
                    ExecutionStep step = new ExecutionStep(config.getName(), input);
                    long stepStart = System.currentTimeMillis();
                    
                    return executeAgent(config, input, conversationId)
                            .map(output -> {
                                step.setOutput(output);
                                step.setDurationMs(System.currentTimeMillis() - stepStart);
                                step.setStatus("success");
                                step.setTimestamp(LocalDateTime.now());
                                return step;
                            })
                            .onErrorResume(e -> {
                                step.setStatus("error");
                                step.setErrorMessage(e.getMessage());
                                step.setDurationMs(System.currentTimeMillis() - stepStart);
                                return Mono.just(step);
                            });
                })
                .toList();

        return Flux.merge(futures)
                .collectList()
                .map(steps -> {
                    result.setSteps(steps);
                    // 合并所有输出
                    StringBuilder sb = new StringBuilder();
                    for (ExecutionStep step : steps) {
                        if (step.getStatus().equals("success")) {
                            sb.append("【").append(step.getAgentName()).append("】\n")
                              .append(step.getOutput()).append("\n\n");
                        }
                    }
                    result.setFinalOutput(sb.toString().trim());
                    result.setTotalDurationMs((int)(System.currentTimeMillis() - startTime));
                    return result;
                });
    }

    /**
     * 路由执行（带过程记录）
     */
    public Mono<ExecutionResult> routingExecuteWithSteps(
            List<AgentConfig> agentConfigs,
            String input,
            String conversationId,
            RoutingFunction routingFunction) {
        
        ExecutionResult result = new ExecutionResult();
        result.setMode("routing");
        long startTime = System.currentTimeMillis();

        // 路由决策步骤
        ExecutionStep routingStep = new ExecutionStep("Router", input);
        long routingStart = System.currentTimeMillis();
        
        String selectedAgentName = routingFunction.route(input, agentConfigs);
        routingStep.setOutput("选择 Agent: " + selectedAgentName);
        routingStep.setDurationMs(System.currentTimeMillis() - routingStart);
        routingStep.setStatus("success");
        result.getSteps().add(routingStep);

        log.info("[RoutingAgent] 路由到 Agent: {}", selectedAgentName);

        return Mono.justOrEmpty(agentConfigs.stream()
                        .filter(c -> c.getName().equals(selectedAgentName))
                        .findFirst())
                .flatMap(config -> {
                    ExecutionStep step = new ExecutionStep(config.getName(), input);
                    long stepStart = System.currentTimeMillis();
                    
                    return executeAgent(config, input, conversationId)
                            .map(output -> {
                                step.setOutput(output);
                                step.setDurationMs(System.currentTimeMillis() - stepStart);
                                step.setStatus("success");
                                step.setTimestamp(LocalDateTime.now());
                                result.getSteps().add(step);
                                return output;
                            });
                })
                .map(finalOutput -> {
                    result.setFinalOutput(finalOutput);
                    result.setTotalDurationMs((int)(System.currentTimeMillis() - startTime));
                    return result;
                })
                .switchIfEmpty(Mono.error(new RuntimeException("未找到匹配的 Agent: " + selectedAgentName)));
    }

    /**
     * 循环执行（带过程记录）
     */
    public Mono<ExecutionResult> loopExecuteWithSteps(
            AgentConfig agentConfig,
            String initialInput,
            String conversationId,
            LoopCondition exitCondition,
            int maxIterations) {
        
        ExecutionResult result = new ExecutionResult();
        result.setMode("loop");
        long startTime = System.currentTimeMillis();

        return Mono.defer(() -> {
            String[] currentInput = {initialInput};
            int[] iteration = {0};

            return Flux.defer(() -> {
                        if (iteration[0] >= maxIterations) {
                            return Flux.empty();
                        }
                        
                        int iterNum = iteration[0] + 1;
                        ExecutionStep step = new ExecutionStep(
                            agentConfig.getName() + " (迭代 " + iterNum + ")", 
                            currentInput[0]
                        );
                        long stepStart = System.currentTimeMillis();
                        
                        return executeAgent(agentConfig, currentInput[0], conversationId)
                                .map(output -> {
                                    step.setOutput(output);
                                    step.setDurationMs(System.currentTimeMillis() - stepStart);
                                    step.setStatus("success");
                                    step.setTimestamp(LocalDateTime.now());
                                    result.getSteps().add(step);
                                    
                                    currentInput[0] = output;
                                    iteration[0]++;
                                    
                                    if (exitCondition.shouldExit(output, iteration[0])) {
                                        result.setFinalOutput(output);
                                        return Optional.of(output);
                                    }
                                    return Optional.<String>empty();
                                });
                    })
                    .filter(Optional::isPresent)
                    .map(Optional::get)
                    .next()
                    .switchIfEmpty(Mono.defer(() -> {
                        // 如果没有提前退出，使用最后一次结果
                        if (!result.getSteps().isEmpty()) {
                            result.setFinalOutput(result.getSteps().get(result.getSteps().size() - 1).getOutput());
                        }
                        return Mono.just(result.getFinalOutput());
                    }))
                    .map(finalOutput -> {
                        result.setTotalDurationMs((int)(System.currentTimeMillis() - startTime));
                        return result;
                    });
        });
    }

    // 保留原有方法以兼容
    public Mono<String> sequentialExecute(List<AgentConfig> agentConfigs, String initialInput, String conversationId) {
        return sequentialExecuteWithSteps(agentConfigs, initialInput, conversationId)
                .map(ExecutionResult::getFinalOutput);
    }

    public Mono<Map<String, String>> parallelExecute(List<AgentConfig> agentConfigs, String input, String conversationId) {
        return parallelExecuteWithSteps(agentConfigs, input, conversationId)
                .map(result -> {
                    Map<String, String> map = new LinkedHashMap<>();
                    for (ExecutionStep step : result.getSteps()) {
                        map.put(step.getAgentName(), step.getOutput());
                    }
                    return map;
                });
    }

    public Mono<String> routingExecute(
            List<AgentConfig> agentConfigs,
            String input,
            String conversationId,
            RoutingFunction routingFunction) {
        return routingExecuteWithSteps(agentConfigs, input, conversationId, routingFunction)
                .map(ExecutionResult::getFinalOutput);
    }

    public Mono<String> loopExecute(
            AgentConfig agentConfig,
            String initialInput,
            String conversationId,
            LoopCondition exitCondition,
            int maxIterations) {
        return loopExecuteWithSteps(agentConfig, initialInput, conversationId, exitCondition, maxIterations)
                .map(ExecutionResult::getFinalOutput);
    }

    /**
     * 执行单个 Agent
     */
    private Mono<String> executeAgent(AgentConfig config, String input, String conversationId) {
        return Mono.fromCallable(() -> {
            try {
                var builder = ReactAgent.builder()
                        .name(config.getName())
                        .model(chatModel)
                        .instruction(config.getInstruction());

                if (checkpointSaver != null) {
                    builder.saver(checkpointSaver);
                }

                if (config.getTools() != null && !config.getTools().isEmpty()) {
                    builder.tools(config.getTools().toArray(new ToolCallback[0]));
                }

                ReactAgent agent = builder.build();

                RunnableConfig runConfig = RunnableConfig.builder()
                        .threadId(conversationId + "-" + config.getName())
                        .build();

                String result = agent.call(input, runConfig).getText();
                log.info("[Agent执行完成] agent={}, outputLength={}", config.getName(), result.length());
                return result;
            } catch (Exception e) {
                log.error("[Agent执行失败] agent={}", config.getName(), e);
                throw new RuntimeException("Agent 执行失败: " + e.getMessage(), e);
            }
        });
    }

    /**
     * 关闭资源
     */
    public void shutdown() {
        executorService.shutdown();
    }

    /**
     * Agent 配置
     */
    public static class AgentConfig {
        private final String name;
        private final String instruction;
        private final List<ToolCallback> tools;
        private final Map<String, Object> metadata;

        public AgentConfig(String name, String instruction) {
            this(name, instruction, null, null);
        }

        public AgentConfig(String name, String instruction, List<ToolCallback> tools, Map<String, Object> metadata) {
            this.name = name;
            this.instruction = instruction;
            this.tools = tools;
            this.metadata = metadata;
        }

        public String getName() { return name; }
        public String getInstruction() { return instruction; }
        public List<ToolCallback> getTools() { return tools; }
        public Map<String, Object> getMetadata() { return metadata; }

        public static Builder builder() { return new Builder(); }

        public static class Builder {
            private String name;
            private String instruction;
            private List<ToolCallback> tools;
            private Map<String, Object> metadata;

            public Builder name(String name) { this.name = name; return this; }
            public Builder instruction(String instruction) { this.instruction = instruction; return this; }
            public Builder tools(List<ToolCallback> tools) { this.tools = tools; return this; }
            public Builder metadata(Map<String, Object> metadata) { this.metadata = metadata; return this; }

            public AgentConfig build() {
                return new AgentConfig(name, instruction, tools, metadata);
            }
        }
    }

    /**
     * 路由函数接口
     */
    @FunctionalInterface
    public interface RoutingFunction {
        String route(String input, List<AgentConfig> availableAgents);
    }

    /**
     * 循环退出条件接口
     */
    @FunctionalInterface
    public interface LoopCondition {
        boolean shouldExit(String lastResult, int iteration);
    }
}
