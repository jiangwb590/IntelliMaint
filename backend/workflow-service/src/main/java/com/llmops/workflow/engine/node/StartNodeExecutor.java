package com.llmops.workflow.engine.node;

import com.llmops.workflow.dto.WorkflowNode;
import com.llmops.workflow.engine.ExecutionContext;
import com.llmops.workflow.engine.NodeExecutionResult;
import com.llmops.workflow.engine.NodeExecutor;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 开始节点执行器
 */
@Component
public class StartNodeExecutor implements NodeExecutor {

    @Override
    public String getNodeType() {
        return "start";
    }

    @Override
    public NodeExecutionResult execute(WorkflowNode node, ExecutionContext context) {
        // 开始节点只需将输入数据传递到输出
        Map<String, Object> outputs = new HashMap<>();
        
        if (node.getOutputs() != null) {
            for (var entry : node.getOutputs().entrySet()) {
                String outputName = entry.getKey();
                Object value = context.getInputs().get(outputName);
                outputs.put(outputName, value);
            }
        }
        
        // 如果没有定义输出，传递所有输入
        if (outputs.isEmpty()) {
            outputs.putAll(context.getInputs());
        }

        return NodeExecutionResult.builder()
                .success(true)
                .outputs(outputs)
                .build();
    }
}
