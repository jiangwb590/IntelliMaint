package com.llmops.workflow.engine.node;

import com.llmops.workflow.dto.WorkflowNode;
import com.llmops.workflow.engine.ExecutionContext;
import com.llmops.workflow.engine.NodeExecutionResult;
import com.llmops.workflow.engine.NodeExecutor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 条件分支节点执行器
 */
@Slf4j
@Component
public class ConditionNodeExecutor implements NodeExecutor {

    @Override
    public String getNodeType() {
        return "condition";
    }

    @Override
    public NodeExecutionResult execute(WorkflowNode node, ExecutionContext context) {
        try {
            // 获取配置
            Map<String, Object> dataConfig = node.getData() != null ? (Map<String, Object>) node.getData().get("config") : null;
            Map<String, Object> config = (dataConfig != null && !dataConfig.isEmpty()) ? dataConfig : new HashMap<>();
            
            // 获取分支列表
            List<Map<String, Object>> branches = (List<Map<String, Object>>) config.get("branches");
            
            if (branches == null || branches.isEmpty()) {
                log.warn("条件节点没有配置分支，使用默认行为");
                return NodeExecutionResult.builder()
                        .success(true)
                        .outputs(Map.of("default", true))
                        .build();
            }

            log.info("条件分支节点执行: nodeId={}, 分支数={}", node.getId(), branches.size());

            // 按顺序评估每个分支条件
            String selectedBranchName = null;
            String selectedBranchId = null;
            Map<String, Object> selectedBranchData = null;

            for (Map<String, Object> branch : branches) {
                String branchId = (String) branch.get("id");
                String branchName = (String) branch.get("name");
                String conditionExpression = (String) branch.get("condition");
                boolean isDefault = Boolean.TRUE.equals(branch.get("default"));

                // 如果是默认分支且没有选中其他分支，则使用它
                if (isDefault && selectedBranchId == null) {
                    selectedBranchId = branchId;
                    selectedBranchName = branchName;
                    selectedBranchData = branch;
                    continue;
                }

                // 评估条件表达式
                if (conditionExpression != null && !conditionExpression.isEmpty()) {
                    boolean conditionResult = evaluateCondition(conditionExpression, context);
                    log.info("评估分支条件: branchId={}, condition={}, result={}", 
                            branchId, conditionExpression, conditionResult);

                    if (conditionResult) {
                        selectedBranchId = branchId;
                        selectedBranchName = branchName;
                        selectedBranchData = branch;
                        break; // 找到满足条件的分支，停止评估
                    }
                }
            }

            if (selectedBranchId == null) {
                log.warn("没有分支条件满足，使用第一个分支");
                if (!branches.isEmpty()) {
                    Map<String, Object> firstBranch = branches.get(0);
                    selectedBranchId = (String) firstBranch.get("id");
                    selectedBranchName = (String) firstBranch.get("name");
                    selectedBranchData = firstBranch;
                }
            }

            log.info("选中分支: branchId={}, branchName={}", selectedBranchId, selectedBranchName);

            // 构建输出
            Map<String, Object> outputs = new HashMap<>();
            outputs.put("selectedBranch", selectedBranchName);
            outputs.put("selectedBranchId", selectedBranchId);
            
            // 将所有分支的状态都输出
            Map<String, Boolean> branchStatus = new HashMap<>();
            for (Map<String, Object> branch : branches) {
                String branchId = (String) branch.get("id");
                branchStatus.put(branchId, branchId.equals(selectedBranchId));
            }
            outputs.put("branchStatus", branchStatus);

            return NodeExecutionResult.builder()
                    .success(true)
                    .outputs(outputs)
                    .selectedBranchId(selectedBranchId)
                    .build();

        } catch (Exception e) {
            log.error("条件分支节点执行失败", e);
            return NodeExecutionResult.builder()
                    .success(false)
                    .errorMessage(e.getMessage())
                    .build();
        }
    }

    /**
     * 评估条件表达式
     * 支持简单的条件判断，如: {{input}} > 0, {{score}} >= 60, {{name}} == "test"
     */
    private boolean evaluateCondition(String expression, ExecutionContext context) {
        // 替换变量
        String evaluatedExpression = replaceVariables(expression, context);

        // 解析表达式
        // 支持的操作符: >, <, >=, <=, ==, !=, contains
        Pattern pattern = Pattern.compile("(.+?)\\s*(>=|<=|==|!=|>|<|contains)\\s*(.+)");
        Matcher matcher = pattern.matcher(evaluatedExpression);

        if (!matcher.find()) {
            // 简单的布尔表达式
            return Boolean.parseBoolean(evaluatedExpression.trim());
        }

        String left = matcher.group(1).trim();
        String operator = matcher.group(2).trim();
        String right = matcher.group(3).trim();

        // 处理字符串引号
        if (right.startsWith("\"") && right.endsWith("\"")) {
            right = right.substring(1, right.length() - 1);
        } else if (right.startsWith("'") && right.endsWith("'")) {
            right = right.substring(1, right.length() - 1);
        }

        // 尝试数值比较
        try {
            double leftValue = Double.parseDouble(left);
            double rightValue = Double.parseDouble(right);

            return switch (operator) {
                case ">" -> leftValue > rightValue;
                case ">=" -> leftValue >= rightValue;
                case "<" -> leftValue < rightValue;
                case "<=" -> leftValue <= rightValue;
                case "==" -> leftValue == rightValue;
                case "!=" -> leftValue != rightValue;
                default -> false;
            };
        } catch (NumberFormatException e) {
            // 字符串比较
            return switch (operator) {
                case "==" -> left.equals(right);
                case "!=" -> !left.equals(right);
                case "contains" -> left.contains(right);
                default -> false;
            };
        }
    }

    /**
     * 替换变量
     */
    private String replaceVariables(String expression, ExecutionContext context) {
        if (expression == null) {
            return null;
        }

        String result = expression;

        // 替换 {{variable}} 格式的变量
        Pattern pattern = Pattern.compile("\\{\\{([^}]+)\\}\\}");
        Matcher matcher = pattern.matcher(expression);

        while (matcher.find()) {
            String variableName = matcher.group(1).trim();
            Object value = context.getVariable(variableName);

            // 如果变量不存在，尝试从节点输出获取
            if (value == null && variableName.contains(".")) {
                String[] parts = variableName.split("\\.", 2);
                Map<String, Object> nodeOutput = context.getNodeOutput(parts[0]);
                if (nodeOutput != null) {
                    value = nodeOutput.get(parts[1]);
                }
            }

            // 如果还是 null，尝试从上下文输入获取
            if (value == null) {
                value = context.getInputs().get(variableName);
            }

            String replacement = value != null ? value.toString() : "null";
            result = result.replace("{{" + variableName + "}}", replacement);
        }

        return result;
    }
}