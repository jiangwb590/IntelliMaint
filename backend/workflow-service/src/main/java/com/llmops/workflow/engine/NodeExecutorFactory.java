package com.llmops.workflow.engine;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 节点执行器工厂
 */
@Component
@RequiredArgsConstructor
public class NodeExecutorFactory {

    private final List<NodeExecutor> executors;
    private final Map<String, NodeExecutor> executorMap = new ConcurrentHashMap<>();

    /**
     * 获取执行器
     */
    public NodeExecutor getExecutor(String nodeType) {
        // 延迟初始化
        if (executorMap.isEmpty()) {
            for (NodeExecutor executor : executors) {
                executorMap.put(executor.getNodeType(), executor);
            }
        }

        NodeExecutor executor = executorMap.get(nodeType);
        if (executor == null) {
            throw new RuntimeException("不支持的节点类型: " + nodeType);
        }
        return executor;
    }
}
