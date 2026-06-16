package com.llmops.workflow.agent.service;

import com.llmops.workflow.agent.dto.AgentExecuteRequestDTO;
import com.llmops.workflow.agent.dto.AgentExecuteResultDTO;
import com.llmops.workflow.agent.dto.AgentThoughtDTO;
import com.llmops.workflow.agent.memory.AgentMemoryService;
import com.llmops.workflow.agent.tools.ToolDefinition;
import com.llmops.workflow.agent.tools.ToolRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Agent执行服务
 * 实现ReAct模式（推理-行动-观察）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentExecutionService {

    private final ToolRegistry toolRegistry;
    private final AgentMemoryService memoryService;
    private final RestTemplate restTemplate = new RestTemplate();

    private static final Pattern ACTION_PATTERN = Pattern.compile(
            "Action:\\s*(\\w+)\\s*\\nAction Input:\\s*(.+?)(?:\\n|$)",
            Pattern.DOTALL | Pattern.CASE_INSENSITIVE
    );
    private static final Pattern FINAL_ANSWER_PATTERN = Pattern.compile(
            "Final Answer:\\s*(.+)$",
            Pattern.DOTALL | Pattern.CASE_INSENSITIVE
    );

    /**
     * 执行Agent任务
     */
    public AgentExecuteResultDTO execute(AgentExecuteRequestDTO request, UUID sessionId) {
        long startTime = System.currentTimeMillis();
        List<AgentThoughtDTO> thoughts = new ArrayList<>();
        List<AgentExecuteResultDTO.ToolUsage> toolUsages = new ArrayList<>();
        Map<String, Integer> toolCallCounts = new HashMap<>();

        String query = request.getQuery();
        int maxIterations = request.getMaxIterations();

        // 添加用户查询到记忆
        if (request.getUseMemory()) {
            memoryService.addMemory(sessionId, "Human", query);
        }

        // 获取可用工具描述
        String toolsDescription = buildToolsDescription(request.getAvailableTools());

        // 获取历史记忆
        String memory = request.getUseMemory() ? memoryService.getFormattedMemories(sessionId) : "";

        String currentThought = "";
        int step = 0;

        try {
            while (step < maxIterations) {
                step++;
                log.debug("Agent step {}: processing", step);

                // 构建Prompt
                String prompt = buildReActPrompt(query, toolsDescription, memory, thoughts);

                // 调用LLM进行思考
                long llmStartTime = System.currentTimeMillis();
                String llmResponse = callLLM(prompt, request.getModelName());
                long llmLatency = System.currentTimeMillis() - llmStartTime;

                // 解析思考过程
                currentThought = llmResponse;

                // 检查是否是最终答案
                Matcher finalAnswerMatcher = FINAL_ANSWER_PATTERN.matcher(llmResponse);
                if (finalAnswerMatcher.find()) {
                    String finalAnswer = finalAnswerMatcher.group(1).trim();

                    // 添加到记忆
                    if (request.getUseMemory()) {
                        memoryService.addMemory(sessionId, "AI", finalAnswer);
                    }

                    // 构建ToolUsage列表
                    for (Map.Entry<String, Integer> entry : toolCallCounts.entrySet()) {
                        toolUsages.add(AgentExecuteResultDTO.ToolUsage.builder()
                                .toolName(entry.getKey())
                                .callCount(entry.getValue())
                                .build());
                    }

                    long totalLatency = System.currentTimeMillis() - startTime;

                    return AgentExecuteResultDTO.builder()
                            .success(true)
                            .finalAnswer(finalAnswer)
                            .thoughts(thoughts)
                            .totalSteps(step)
                            .totalLatencyMs(totalLatency)
                            .toolUsages(toolUsages)
                            .build();
                }

                // 解析Action
                Matcher actionMatcher = ACTION_PATTERN.matcher(llmResponse);
                if (actionMatcher.find()) {
                    String actionName = actionMatcher.group(1).trim();
                    String actionInput = actionMatcher.group(2).trim();

                    // 执行工具
                    long toolStartTime = System.currentTimeMillis();
                    Object observation = executeTool(actionName, actionInput);
                    long toolLatency = System.currentTimeMillis() - toolStartTime;

                    // 记录工具调用
                    toolCallCounts.merge(actionName, 1, Integer::sum);

                    // 创建思考记录
                    AgentThoughtDTO thought = AgentThoughtDTO.builder()
                            .step(step)
                            .thought(extractThought(llmResponse))
                            .action(actionName)
                            .actionInput(actionInput)
                            .observation(observation != null ? observation.toString() : "")
                            .latencyMs(llmLatency + toolLatency)
                            .build();

                    thoughts.add(thought);

                    // 更新记忆
                    memory += String.format("\nStep %d: Used %s with input '%s' and got observation: %s",
                            step, actionName, actionInput, observation);

                    log.debug("Agent step {}: action={}, observation={}", step, actionName, observation);
                } else {
                    // 没有识别到Action，视为直接回答
                    String answer = llmResponse.trim();

                    if (request.getUseMemory()) {
                        memoryService.addMemory(sessionId, "AI", answer);
                    }

                    long totalLatency = System.currentTimeMillis() - startTime;

                    return AgentExecuteResultDTO.builder()
                            .success(true)
                            .finalAnswer(answer)
                            .thoughts(thoughts)
                            .totalSteps(step)
                            .totalLatencyMs(totalLatency)
                            .toolUsages(toolUsages)
                            .build();
                }
            }

            // 达到最大迭代次数
            return AgentExecuteResultDTO.builder()
                    .success(false)
                    .finalAnswer("达到最大迭代次数限制，未能完成任务")
                    .thoughts(thoughts)
                    .totalSteps(step)
                    .totalLatencyMs(System.currentTimeMillis() - startTime)
                    .toolUsages(toolUsages)
                    .build();

        } catch (Exception e) {
            log.error("Agent execution failed", e);
            return AgentExecuteResultDTO.builder()
                    .success(false)
                    .finalAnswer("执行失败: " + e.getMessage())
                    .thoughts(thoughts)
                    .totalSteps(step)
                    .totalLatencyMs(System.currentTimeMillis() - startTime)
                    .toolUsages(toolUsages)
                    .build();
        }
    }

    /**
     * 构建ReAct Prompt
     */
    private String buildReActPrompt(String query, String toolsDescription, String memory,
                                    List<AgentThoughtDTO> previousThoughts) {
        StringBuilder prompt = new StringBuilder();

        prompt.append("You are an intelligent AI assistant that can use tools to help answer questions.\n\n");
        prompt.append(toolsDescription);
        prompt.append("\n\n");

        if (!memory.isEmpty()) {
            prompt.append("Previous conversation:\n").append(memory).append("\n\n");
        }

        if (!previousThoughts.isEmpty()) {
            prompt.append("Previous steps:\n");
            for (AgentThoughtDTO thought : previousThoughts) {
                prompt.append(String.format("Step %d:\n", thought.getStep()));
                prompt.append(String.format("Thought: %s\n", thought.getThought()));
                prompt.append(String.format("Action: %s\n", thought.getAction()));
                prompt.append(String.format("Action Input: %s\n", thought.getActionInput()));
                prompt.append(String.format("Observation: %s\n\n", thought.getObservation()));
            }
        }

        prompt.append("Now answer the following question. Think step by step.\n\n");
        prompt.append("Question: ").append(query).append("\n\n");
        prompt.append("Format your response as follows:\n");
        prompt.append("Thought: [your reasoning about what to do next]\n");
        prompt.append("Action: [tool name if needed, or 'Final Answer' if done]\n");
        prompt.append("Action Input: [input to the tool, or your final answer]\n\n");
        prompt.append("Thought: ");

        return prompt.toString();
    }

    /**
     * 构建工具描述
     */
    private String buildToolsDescription(List<String> availableTools) {
        if (availableTools == null || availableTools.isEmpty()) {
            return toolRegistry.getToolsDescription();
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Available tools:\n\n");

        for (String toolName : availableTools) {
            ToolDefinition tool = toolRegistry.getTool(toolName);
            if (tool != null) {
                sb.append(tool.toJsonSchema()).append("\n\n");
            }
        }

        return sb.toString();
    }

    /**
     * 执行工具
     */
    private Object executeTool(String toolName, String input) {
        if (!toolRegistry.hasTool(toolName)) {
            return "Error: Tool '" + toolName + "' not found";
        }

        try {
            // 解析输入为Map
            Map<String, Object> params = parseToolInput(input);

            // 执行工具
            ToolRegistry.ToolExecutor executor = toolRegistry.getExecutor(toolName);
            return executor.execute(params);

        } catch (Exception e) {
            log.error("Tool execution failed: {} with input {}", toolName, input, e);
            return "Error: " + e.getMessage();
        }
    }

    /**
     * 解析工具输入
     */
    private Map<String, Object> parseToolInput(String input) {
        Map<String, Object> params = new HashMap<>();

        // 尝试解析JSON格式
        if (input.trim().startsWith("{")) {
            try {
                // 简单JSON解析，实际应该使用JSON库
                String cleanInput = input.trim();
                cleanInput = cleanInput.substring(1, cleanInput.length() - 1);

                String[] pairs = cleanInput.split(",");
                for (String pair : pairs) {
                    String[] keyValue = pair.split(":");
                    if (keyValue.length == 2) {
                        String key = keyValue[0].trim().replaceAll("\"", "");
                        String value = keyValue[1].trim().replaceAll("\"", "");
                        params.put(key, value);
                    }
                }
            } catch (Exception e) {
                params.put("query", input);
            }
        } else {
            // 简单字符串作为query参数
            params.put("query", input);
        }

        return params;
    }

    /**
     * 调用LLM
     */
    private String callLLM(String prompt, String modelName) {
        // 这里应该调用ai-service的接口
        // 为了演示，返回模拟响应

        // 模拟思考和工具调用
        if (prompt.contains("weather") || prompt.contains("天气")) {
            return "I need to check the weather for this location.\n" +
                   "Action: weather\n" +
                   "Action Input: Beijing";
        }

        if (prompt.contains("calculate") || prompt.contains("计算")) {
            return "I need to perform a calculation.\n" +
                   "Action: calculator\n" +
                   "Action Input: 2+2";
        }

        if (prompt.contains("search") || prompt.contains("查询")) {
            return "I need to search for information.\n" +
                   "Action: search\n" +
                   "Action Input: artificial intelligence";
        }

        // 模拟直接回答
        return "Final Answer: This is a simulated response from the agent. " +
               "In a real implementation, this would call the LLM service to generate a response based on the prompt and available tools.";
    }

    /**
     * 提取思考内容
     */
    private String extractThought(String llmResponse) {
        int thoughtEnd = llmResponse.toLowerCase().indexOf("action:");
        if (thoughtEnd > 0) {
            return llmResponse.substring(0, thoughtEnd).replace("Thought:", "").trim();
        }
        return llmResponse.trim();
    }

    /**
     * 清除会话记忆
     */
    public void clearSession(UUID sessionId) {
        memoryService.clearMemory(sessionId);
    }
}