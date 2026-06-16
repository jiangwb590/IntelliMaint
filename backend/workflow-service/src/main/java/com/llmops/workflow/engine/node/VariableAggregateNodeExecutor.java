package com.llmops.workflow.engine.node;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.workflow.dto.WorkflowNode;
import com.llmops.workflow.engine.ExecutionContext;
import com.llmops.workflow.engine.NodeExecutionResult;
import com.llmops.workflow.engine.NodeExecutor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * 变量聚合节点执行器
 * 将多个分支的输出聚合为一个结构化结果
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VariableAggregateNodeExecutor implements NodeExecutor {

    private final ObjectMapper objectMapper;

    @Override
    public String getNodeType() {
        return "variable_aggregate";
    }

    @Override
    public NodeExecutionResult execute(WorkflowNode node, ExecutionContext context) {
        log.info("===== 变量聚合节点开始执行 =====");
        log.info("节点ID: {}", node.getId());
        
        Map<String, Object> config = node.getConfig() != null ? node.getConfig() : new HashMap<>();
        
        try {
            // 获取聚合模式
            String aggregateMode = (String) config.getOrDefault("aggregateMode", "merge");
            // merge: 合并为对象
            // list: 收集为数组
            // concat: 拼接字符串
            // first: 取第一个非空值
            
            // 获取要聚合的变量配置
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> variableConfigs = (List<Map<String, Object>>) config.get("variables");
            
            if (variableConfigs == null || variableConfigs.isEmpty()) {
                // 默认聚合所有前置节点的输出
                variableConfigs = detectPreviousNodes(node, context);
            }
            
            Map<String, Object> outputs = new HashMap<>();
            
            switch (aggregateMode) {
                case "merge":
                    outputs = aggregateMerge(variableConfigs, context);
                    break;
                case "list":
                    outputs = aggregateList(variableConfigs, context);
                    break;
                case "concat":
                    outputs = aggregateConcat(variableConfigs, context, config);
                    break;
                case "first":
                    outputs = aggregateFirst(variableConfigs, context);
                    break;
                case "template":
                    outputs = aggregateTemplate(variableConfigs, context, config);
                    break;
                default:
                    outputs = aggregateMerge(variableConfigs, context);
            }
            
            log.info("变量聚合完成: mode={}, outputKeys={}", aggregateMode, outputs.keySet());
            
            return NodeExecutionResult.builder()
                    .success(true)
                    .outputs(outputs)
                    .build();
                    
        } catch (Exception e) {
            log.error("变量聚合节点执行失败", e);
            return NodeExecutionResult.builder()
                    .success(false)
                    .errorMessage("变量聚合失败: " + e.getMessage())
                    .build();
        }
    }
    
    /**
     * 检测前置节点
     */
    private List<Map<String, Object>> detectPreviousNodes(WorkflowNode node, ExecutionContext context) {
        List<Map<String, Object>> configs = new ArrayList<>();
        
        // 从上下文获取所有节点输出
        Map<String, Map<String, Object>> allOutputs = context.getAllNodeOutputs();
        
        for (Map.Entry<String, Map<String, Object>> entry : allOutputs.entrySet()) {
            Map<String, Object> config = new HashMap<>();
            config.put("source", entry.getKey() + ".output");
            config.put("target", entry.getKey());
            configs.add(config);
        }
        
        return configs;
    }
    
    /**
     * 合并模式：将多个变量合并为一个对象
     */
    private Map<String, Object> aggregateMerge(List<Map<String, Object>> variableConfigs, ExecutionContext context) {
        Map<String, Object> result = new HashMap<>();
        
        for (Map<String, Object> varConfig : variableConfigs) {
            String source = (String) varConfig.get("source");
            String target = (String) varConfig.get("target");
            
            Object value = resolveValue(source, context);
            
            if (value != null) {
                if (target != null && !target.isEmpty()) {
                    result.put(target, value);
                } else {
                    // 如果没有指定目标名称，使用源名称
                    String[] parts = source.split("\\.");
                    String key = parts[parts.length - 1];
                    result.put(key, value);
                }
            }
        }
        
        // 添加特殊输出
        result.put("merged", result);
        
        return result;
    }
    
    /**
     * 列表模式：将多个变量收集为数组
     */
    private Map<String, Object> aggregateList(List<Map<String, Object>> variableConfigs, ExecutionContext context) {
        List<Object> list = new ArrayList<>();
        
        for (Map<String, Object> varConfig : variableConfigs) {
            String source = (String) varConfig.get("source");
            Object value = resolveValue(source, context);
            
            if (value != null) {
                list.add(value);
            }
        }
        
        return Map.of(
                "list", list,
                "count", list.size()
        );
    }
    
    /**
     * 拼接模式：将多个字符串拼接
     */
    private Map<String, Object> aggregateConcat(
            List<Map<String, Object>> variableConfigs, 
            ExecutionContext context,
            Map<String, Object> config) {
        
        String separator = (String) config.getOrDefault("separator", "\n");
        StringBuilder sb = new StringBuilder();
        
        for (Map<String, Object> varConfig : variableConfigs) {
            String source = (String) varConfig.get("source");
            Object value = resolveValue(source, context);
            
            if (value != null) {
                if (sb.length() > 0) {
                    sb.append(separator);
                }
                sb.append(value.toString());
            }
        }
        
        return Map.of(
                "text", sb.toString(),
                "length", sb.length()
        );
    }
    
    /**
     * 取第一个非空值模式
     */
    private Map<String, Object> aggregateFirst(List<Map<String, Object>> variableConfigs, ExecutionContext context) {
        Object firstValue = null;
        String firstSource = null;
        
        for (Map<String, Object> varConfig : variableConfigs) {
            String source = (String) varConfig.get("source");
            Object value = resolveValue(source, context);
            
            if (value != null) {
                firstValue = value;
                firstSource = source;
                break;
            }
        }
        
        return Map.of(
                "value", firstValue != null ? firstValue : "",
                "source", firstSource != null ? firstSource : ""
        );
    }
    
    /**
     * 模板模式：使用模板格式化输出
     */
    private Map<String, Object> aggregateTemplate(
            List<Map<String, Object>> variableConfigs,
            ExecutionContext context,
            Map<String, Object> config) {
        
        String template = (String) config.get("template");
        
        if (template == null || template.isEmpty()) {
            return aggregateMerge(variableConfigs, context);
        }
        
        // 收集所有变量
        Map<String, Object> variables = new HashMap<>();
        for (Map<String, Object> varConfig : variableConfigs) {
            String source = (String) varConfig.get("source");
            String target = (String) varConfig.get("target");
            
            Object value = resolveValue(source, context);
            
            if (value != null && target != null) {
                variables.put(target, value);
            }
        }
        
        // 替换模板中的变量
        String result = template;
        for (Map.Entry<String, Object> entry : variables.entrySet()) {
            result = result.replace("{{" + entry.getKey() + "}}", 
                    entry.getValue() != null ? entry.getValue().toString() : "");
        }
        
        return Map.of(
                "text", result,
                "variables", variables
        );
    }
    
    /**
     * 解析值
     */
    private Object resolveValue(String source, ExecutionContext context) {
        if (source == null || source.isEmpty()) {
            return null;
        }
        
        // 格式: nodeId.field 或变量名
        if (source.contains(".")) {
            String[] parts = source.split("\\.", 2);
            Map<String, Object> nodeOutput = context.getNodeOutput(parts[0]);
            if (nodeOutput != null) {
                return getNestedValue(nodeOutput, parts[1]);
            }
        } else {
            return context.getVariable(source);
        }
        
        return null;
    }
    
    /**
     * 获取嵌套值
     */
    @SuppressWarnings("unchecked")
    private Object getNestedValue(Map<String, Object> map, String path) {
        String[] keys = path.split("\\.");
        Object current = map;
        
        for (String key : keys) {
            if (current instanceof Map) {
                current = ((Map<String, Object>) current).get(key);
            } else {
                return null;
            }
        }
        
        return current;
    }
}
