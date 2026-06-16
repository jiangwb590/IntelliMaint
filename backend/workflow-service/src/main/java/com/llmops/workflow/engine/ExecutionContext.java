package com.llmops.workflow.engine;

import lombok.Data;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 执行上下文
 */
@Data
public class ExecutionContext {

    private final UUID executionId;
    private final Map<String, Object> inputs;
    private final Map<String, Object> outputs = new ConcurrentHashMap<>();
    private final Map<String, Map<String, Object>> nodeOutputs = new ConcurrentHashMap<>();
    private final Map<String, NodeState> nodeStates = new ConcurrentHashMap<>();
    private final Instant startTime;
    private volatile boolean stopped = false;
    private volatile boolean paused = false;
    
    // 最终输出（结束节点的输出）
    private Map<String, Object> finalOutputs = null;

    public ExecutionContext(UUID executionId, Map<String, Object> inputs) {
        this.executionId = executionId;
        this.inputs = inputs != null ? inputs : new HashMap<>();
        this.startTime = Instant.now();
    }

    /**
     * 获取执行耗时（毫秒）
     */
    public long getDuration() {
        return Duration.between(startTime, Instant.now()).toMillis();
    }

    /**
     * 设置节点输出
     */
    public void setNodeOutput(String nodeId, Map<String, Object> output) {
        nodeOutputs.put(nodeId, output);
        // 同时保存到全局输出，方便后续节点引用
        if (output != null) {
            outputs.putAll(output);
        }
    }
    
    /**
     * 设置最终输出（结束节点的输出）
     */
    public void setFinalOutputs(Map<String, Object> outputs) {
        this.finalOutputs = outputs;
    }

    /**
     * 获取节点输出
     */
    public Map<String, Object> getNodeOutput(String nodeId) {
        return nodeOutputs.get(nodeId);
    }

    /**
     * 获取所有节点输出
     */
    public Map<String, Map<String, Object>> getAllNodeOutputs() {
        return Collections.unmodifiableMap(nodeOutputs);
    }
    
    /**
     * 获取最终输出结果
     * 如果设置了 finalOutputs，则返回 finalOutputs，否则返回所有输出的合并
     */
    public Map<String, Object> getOutputs() {
        if (finalOutputs != null) {
            return finalOutputs;
        }
        return outputs;
    }

    /**
     * 记录节点执行状态
     */
    public void recordNodeExecution(String nodeId, String status, String errorMessage) {
        NodeState state = new NodeState();
        state.setNodeId(nodeId);
        state.setStatus(status);
        state.setErrorMessage(errorMessage);
        state.setExecuteTime(System.currentTimeMillis());
        nodeStates.put(nodeId, state);
    }

    /**
     * 获取变量值
     */
    public Object getVariable(String name) {
        // 优先从输入获取
        if (inputs.containsKey(name)) {
            return inputs.get(name);
        }
        // 从输出获取
        return outputs.get(name);
    }

    /**
     * 设置变量值
     */
    public void setVariable(String name, Object value) {
        outputs.put(name, value);
    }

    /**
     * 检查是否已暂停
     */
    public boolean isPaused() {
        return paused;
    }

    /**
     * 设置暂停状态
     */
    public void setPaused(boolean paused) {
        this.paused = paused;
    }

    /**
     * 节点状态
     */
    @Data
    public static class NodeState {
        private String nodeId;
        private String status;
        private String errorMessage;
        private long executeTime;
    }
}
