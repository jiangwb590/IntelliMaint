package com.llmops.workflow.agent.tools;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * 工具注册表
 */
@Slf4j
@Component
public class ToolRegistry {

    private final Map<String, ToolDefinition> tools = new HashMap<>();
    private final Map<String, ToolExecutor> executors = new HashMap<>();

    @PostConstruct
    public void init() {
        // 注册内置工具
        registerBuiltInTools();
        log.info("Tool registry initialized with {} tools", tools.size());
    }

    /**
     * 注册工具
     */
    public void registerTool(ToolDefinition tool, ToolExecutor executor) {
        tools.put(tool.getName(), tool);
        executors.put(tool.getName(), executor);
        log.info("Registered tool: {}", tool.getName());
    }

    /**
     * 获取工具定义
     */
    public ToolDefinition getTool(String name) {
        return tools.get(name);
    }

    /**
     * 获取所有工具
     */
    public List<ToolDefinition> getAllTools() {
        return new ArrayList<>(tools.values());
    }

    /**
     * 获取工具执行器
     */
    public ToolExecutor getExecutor(String name) {
        return executors.get(name);
    }

    /**
     * 检查工具是否存在
     */
    public boolean hasTool(String name) {
        return tools.containsKey(name);
    }

    /**
     * 获取工具描述（用于Prompt）
     */
    public String getToolsDescription() {
        StringBuilder sb = new StringBuilder();
        sb.append("Available tools:\n\n");

        for (ToolDefinition tool : tools.values()) {
            sb.append(tool.toJsonSchema()).append("\n\n");
        }

        return sb.toString();
    }

    private void registerBuiltInTools() {
        // 搜索工具
        registerTool(
            ToolDefinition.builder()
                .name("search")
                .description("Search for information in knowledge base or web")
                .parameters(Arrays.asList(
                    ToolDefinition.Parameter.builder()
                        .name("query")
                        .type("string")
                        .description("The search query")
                        .required(true)
                        .build(),
                    ToolDefinition.Parameter.builder()
                        .name("source")
                        .type("string")
                        .description("Search source: 'knowledge_base' or 'web'")
                        .required(false)
                        .defaultValue("knowledge_base")
                        .build()
                ))
                .build(),
            params -> {
                // 模拟搜索
                return "Search results for: " + params.get("query");
            }
        );

        // 计算器工具
        registerTool(
            ToolDefinition.builder()
                .name("calculator")
                .description("Perform mathematical calculations")
                .parameters(Arrays.asList(
                    ToolDefinition.Parameter.builder()
                        .name("expression")
                        .type("string")
                        .description("Mathematical expression to evaluate")
                        .required(true)
                        .build()
                ))
                .build(),
            params -> {
                String expression = (String) params.get("expression");
                try {
                    return evaluateExpression(expression);
                } catch (Exception e) {
                    return "Error: " + e.getMessage();
                }
            }
        );

        // 天气查询工具
        registerTool(
            ToolDefinition.builder()
                .name("weather")
                .description("Get weather information for a location")
                .parameters(Arrays.asList(
                    ToolDefinition.Parameter.builder()
                        .name("location")
                        .type("string")
                        .description("City name or location")
                        .required(true)
                        .build(),
                    ToolDefinition.Parameter.builder()
                        .name("days")
                        .type("integer")
                        .description("Number of days to forecast")
                        .required(false)
                        .defaultValue(1)
                        .build()
                ))
                .build(),
            params -> {
                String location = (String) params.get("location");
                return "Weather for " + location + ": Sunny, 25°C";
            }
        );
    }

    private String evaluateExpression(String expression) {
        try {
            expression = expression.replaceAll("\\s+", "");

            if (expression.contains("+")) {
                String[] parts = expression.split("\\+");
                double sum = 0;
                for (String part : parts) {
                    sum += Double.parseDouble(part);
                }
                return String.valueOf(sum);
            }

            if (expression.contains("-")) {
                String[] parts = expression.split("-");
                double result = Double.parseDouble(parts[0]);
                for (int i = 1; i < parts.length; i++) {
                    result -= Double.parseDouble(parts[i]);
                }
                return String.valueOf(result);
            }

            return expression;
        } catch (Exception e) {
            return "Invalid expression";
        }
    }

    @FunctionalInterface
    public interface ToolExecutor {
        Object execute(Map<String, Object> parameters);
    }
}