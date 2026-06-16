package com.llmops.workflow.engine.node;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.workflow.dto.WorkflowNode;
import com.llmops.workflow.engine.ExecutionContext;
import com.llmops.workflow.engine.NodeExecutionResult;
import com.llmops.workflow.engine.NodeExecutor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 循环节点执行器
 * 支持固定次数循环和条件循环
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LoopNodeExecutor implements NodeExecutor {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ExpressionParser expressionParser = new SpelExpressionParser();

    @Override
    public String getNodeType() {
        return "loop";
    }

    @Override
    public NodeExecutionResult execute(WorkflowNode node, ExecutionContext context) {
        log.info("===== 循环节点开始执行 =====");
        log.info("节点ID: {}", node.getId());
        
        // 获取配置
        Map<String, Object> dataConfig = node.getData() != null ? 
            (Map<String, Object>) node.getData().get("config") : null;
        Map<String, Object> config = (dataConfig != null && !dataConfig.isEmpty()) ? dataConfig : new HashMap<>();
        
        log.info("节点配置: {}", config);
        
        // 获取循环类型
        String loopType = (String) config.getOrDefault("loopType", "count");
        int maxIterations = 100; // 最大迭代次数，防止无限循环
        
        List<Map<String, Object>> iterationResults = new ArrayList<>();
        int totalIterations = 0;
        
        try {
            if ("count".equals(loopType)) {
                // 固定次数循环
                int count = config.get("count") != null ? 
                    ((Number) config.get("count")).intValue() : 1;
                count = Math.min(count, maxIterations);
                
                log.info("固定次数循环: count={}", count);
                
                for (int i = 0; i < count; i++) {
                    log.info("执行循环迭代: {}/{}", i + 1, count);
                    
                    // 设置循环变量
                    context.setVariable("loopIndex", i);
                    context.setVariable("loopCount", count);
                    context.setVariable("loopFirst", i == 0);
                    context.setVariable("loopLast", i == count - 1);
                    
                    // 记录本次迭代结果
                    Map<String, Object> iterationResult = new HashMap<>();
                    iterationResult.put("index", i);
                    iterationResult.put("timestamp", System.currentTimeMillis());
                    iterationResults.add(iterationResult);
                    
                    totalIterations++;
                    
                    // 注意：实际的循环体执行由 WorkflowEngine 处理
                    // 这里只是准备循环变量和记录迭代次数
                }
                
            } else if ("condition".equals(loopType)) {
                // 条件循环
                String condition = (String) config.get("condition");
                log.info("条件循环: condition={}", condition);
                
                while (totalIterations < maxIterations) {
                    // 设置循环变量
                    context.setVariable("loopIndex", totalIterations);
                    context.setVariable("loopFirst", totalIterations == 0);
                    
                    // 评估条件
                    boolean shouldContinue = evaluateCondition(condition, context);
                    log.info("条件评估结果: iteration={}, condition={}", totalIterations, shouldContinue);
                    
                    if (!shouldContinue) {
                        break;
                    }
                    
                    // 记录本次迭代结果
                    Map<String, Object> iterationResult = new HashMap<>();
                    iterationResult.put("index", totalIterations);
                    iterationResult.put("timestamp", System.currentTimeMillis());
                    iterationResults.add(iterationResult);
                    
                    totalIterations++;
                }
                
                log.info("条件循环结束: totalIterations={}", totalIterations);
                
            } else if ("forEach".equals(loopType)) {
                // 遍历循环（遍历数组或列表）
                String arrayVariable = (String) config.get("arrayVariable");
                Object arrayValue = context.getVariable(arrayVariable);
                
                List<?> items = new ArrayList<>();
                if (arrayValue instanceof List) {
                    items = (List<?>) arrayValue;
                } else if (arrayValue instanceof String) {
                    // 尝试解析JSON数组
                    try {
                        items = objectMapper.readValue((String) arrayValue, List.class);
                    } catch (Exception e) {
                        log.warn("无法解析数组变量: {}", arrayVariable);
                    }
                }
                
                int count = Math.min(items.size(), maxIterations);
                log.info("遍历循环: arrayVariable={}, itemCount={}", arrayVariable, count);
                
                for (int i = 0; i < count; i++) {
                    Object item = items.get(i);
                    log.info("执行遍历迭代: {}/{}, item={}", i + 1, count, item);
                    
                    // 设置循环变量
                    context.setVariable("loopIndex", i);
                    context.setVariable("loopItem", item);
                    context.setVariable("loopCount", count);
                    context.setVariable("loopFirst", i == 0);
                    context.setVariable("loopLast", i == count - 1);
                    
                    // 记录本次迭代结果
                    Map<String, Object> iterationResult = new HashMap<>();
                    iterationResult.put("index", i);
                    iterationResult.put("item", item);
                    iterationResult.put("timestamp", System.currentTimeMillis());
                    iterationResults.add(iterationResult);
                    
                    totalIterations++;
                }
            }
            
            // 构建输出
            Map<String, Object> outputs = new HashMap<>();
            outputs.put("totalIterations", totalIterations);
            outputs.put("iterationResults", iterationResults);
            outputs.put("loopType", loopType);
            
            log.info("循环节点执行完成: totalIterations={}", totalIterations);
            
            return NodeExecutionResult.builder()
                    .success(true)
                    .outputs(outputs)
                    .build();
            
        } catch (Exception e) {
            log.error("循环节点执行失败", e);
            return NodeExecutionResult.builder()
                    .success(false)
                    .errorMessage(e.getMessage())
                    .build();
        }
    }
    
    /**
     * 评估条件表达式
     */
    private boolean evaluateCondition(String condition, ExecutionContext context) {
        if (condition == null || condition.isEmpty()) {
            return false;
        }
        
        try {
            // 替换变量引用
            String processedCondition = replaceVariables(condition, context);
            
            // 使用 Spring EL 解析表达式
            StandardEvaluationContext evalContext = new StandardEvaluationContext();
            
            // 添加上下文变量
            evalContext.setVariable("loopIndex", context.getVariable("loopIndex"));
            evalContext.setVariable("outputs", context.getOutputs());
            
            // 解析并执行表达式
            Boolean result = expressionParser.parseExpression(processedCondition)
                    .getValue(evalContext, Boolean.class);
            
            return result != null && result;
            
        } catch (Exception e) {
            log.error("评估条件表达式失败: {}", condition, e);
            return false;
        }
    }
    
    /**
     * 替换变量引用
     */
    private String replaceVariables(String value, ExecutionContext context) {
        if (value == null) {
            return null;
        }
        
        String result = value;
        Pattern pattern = Pattern.compile("\\{\\{([^}]+)\\}\\}");
        Matcher matcher = pattern.matcher(value);
        
        while (matcher.find()) {
            String variableName = matcher.group(1).trim();
            Object variableValue = context.getVariable(variableName);
            
            // 如果变量名包含 "."，尝试从节点输出获取
            if (variableValue == null && variableName.contains(".")) {
                String[] parts = variableName.split("\\.", 2);
                Map<String, Object> nodeOutput = context.getNodeOutput(parts[0]);
                if (nodeOutput != null) {
                    variableValue = nodeOutput.get(parts[1]);
                }
            }
            
            String replacement = variableValue != null ? variableValue.toString() : "";
            result = result.replace("{{" + variableName + "}}", replacement);
        }
        
        return result;
    }
}
