package com.llmops.workflow.engine.node;

import com.llmops.workflow.dto.WorkflowNode;
import com.llmops.workflow.engine.ExecutionContext;
import com.llmops.workflow.engine.NodeExecutionResult;
import com.llmops.workflow.engine.NodeExecutor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 结束节点执行器
 */
@Slf4j
@Component
public class EndNodeExecutor implements NodeExecutor {

    @Override
    public String getNodeType() {
        return "end";
    }

    @Override
    public NodeExecutionResult execute(WorkflowNode node, ExecutionContext context) {
        Map<String, Object> outputs = new HashMap<>();
        
        // 获取配置 - 优先从 config 获取，如果为空则从 data.config 获取
        Map<String, Object> config = node.getConfig();
        if (config == null && node.getData() != null) {
            @SuppressWarnings("unchecked")
            Map<String, Object> dataConfig = (Map<String, Object>) node.getData().get("config");
            config = dataConfig;
        }
        
        // 处理 outputMappings 配置
        if (config != null && config.containsKey("outputMappings")) {
            @SuppressWarnings("unchecked")
            Map<String, String> outputMappings = (Map<String, String>) config.get("outputMappings");
            log.info("处理输出映射: {}", outputMappings);
            
            for (Map.Entry<String, String> mapping : outputMappings.entrySet()) {
                String outputKey = mapping.getKey();
                String valueRef = mapping.getValue();
                
                Object value = resolveValue(valueRef, context);
                if (value != null) {
                    outputs.put(outputKey, value);
                    log.info("输出映射: {} = {}", outputKey, value);
                }
            }
        }
        
        // 兼容旧的 inputs 配置方式
        if (outputs.isEmpty() && node.getInputs() != null) {
            for (var entry : node.getInputs().entrySet()) {
                String inputName = entry.getKey();
                var inputDef = entry.getValue();
                
                // 从源获取值
                if (inputDef.getSource() != null) {
                    Object value = context.getVariable(inputDef.getSource());
                    outputs.put(inputName, value);
                }
            }
        }

        return NodeExecutionResult.builder()
                .success(true)
                .outputs(outputs)
                .build();
    }
    
    /**
     * 解析变量引用
     * 格式: {{nodeId.field}} 或直接变量名
     */
    private Object resolveValue(String valueRef, ExecutionContext context) {
        if (valueRef == null || valueRef.isEmpty()) {
            return null;
        }
        
        String ref = valueRef.trim();
        
        // 检查是否是变量引用格式 {{...}}
        if (ref.startsWith("{{") && ref.endsWith("}}")) {
            String varName = ref.substring(2, ref.length() - 2).trim();
            
            // 检查是否包含节点引用 (nodeId.field)
            if (varName.contains(".")) {
                String[] parts = varName.split("\\.", 2);
                String nodeId = parts[0];
                String fieldName = parts[1];
                
                Map<String, Object> nodeOutput = context.getNodeOutput(nodeId);
                if (nodeOutput != null) {
                    return nodeOutput.get(fieldName);
                }
            } else {
                return context.getVariable(varName);
            }
        }
        
        // 直接返回原始值
        return ref;
    }
}
