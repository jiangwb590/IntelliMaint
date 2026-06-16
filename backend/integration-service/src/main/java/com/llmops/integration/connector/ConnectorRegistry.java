package com.llmops.integration.connector;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 连接器注册表
 * 管理所有已注册的连接器实例
 */
@Slf4j
@Component
public class ConnectorRegistry {

    /**
     * 连接器实例映射: connectorId -> Connector
     */
    private final Map<String, Connector> connectors = new ConcurrentHashMap<>();

    /**
     * 类型索引: ConnectorType -> Set<connectorId>
     */
    private final Map<Connector.ConnectorType, Set<String>> typeIndex = new ConcurrentHashMap<>();

    /**
     * 注册连接器
     */
    public void register(Connector connector) {
        String connectorId = connector.getName() + "-" + System.currentTimeMillis();
        connectors.put(connectorId, connector);
        
        typeIndex.computeIfAbsent(connector.getType(), k -> ConcurrentHashMap.newKeySet())
                .add(connectorId);
        
        log.info("[ConnectorRegistry] Registered connector: id={}, type={}", 
                connectorId, connector.getType());
    }

    /**
     * 注册连接器（指定ID）
     */
    public void register(String connectorId, Connector connector) {
        connectors.put(connectorId, connector);
        
        typeIndex.computeIfAbsent(connector.getType(), k -> ConcurrentHashMap.newKeySet())
                .add(connectorId);
        
        log.info("[ConnectorRegistry] Registered connector: id={}, type={}", 
                connectorId, connector.getType());
    }

    /**
     * 注销连接器
     */
    public void unregister(String connectorId) {
        Connector connector = connectors.remove(connectorId);
        if (connector != null) {
            typeIndex.getOrDefault(connector.getType(), Collections.emptySet())
                    .remove(connectorId);
            connector.shutdown();
            log.info("[ConnectorRegistry] Unregistered connector: id={}", connectorId);
        }
    }

    /**
     * 获取连接器
     */
    public Optional<Connector> getConnector(String connectorId) {
        return Optional.ofNullable(connectors.get(connectorId));
    }

    /**
     * 获取所有连接器
     */
    public Collection<Connector> getAllConnectors() {
        return Collections.unmodifiableCollection(connectors.values());
    }

    /**
     * 按类型获取连接器
     */
    public List<Connector> getConnectorsByType(Connector.ConnectorType type) {
        Set<String> ids = typeIndex.getOrDefault(type, Collections.emptySet());
        List<Connector> result = new ArrayList<>();
        for (String id : ids) {
            Connector connector = connectors.get(id);
            if (connector != null) {
                result.add(connector);
            }
        }
        return result;
    }

    /**
     * 获取连接器数量
     */
    public int size() {
        return connectors.size();
    }

    /**
     * 按类型统计
     */
    public Map<Connector.ConnectorType, Integer> countByType() {
        Map<Connector.ConnectorType, Integer> result = new EnumMap<>(Connector.ConnectorType.class);
        for (Map.Entry<Connector.ConnectorType, Set<String>> entry : typeIndex.entrySet()) {
            result.put(entry.getKey(), entry.getValue().size());
        }
        return result;
    }

    /**
     * 清空所有连接器
     */
    public void clear() {
        connectors.values().forEach(Connector::shutdown);
        connectors.clear();
        typeIndex.clear();
        log.info("[ConnectorRegistry] All connectors cleared");
    }
}
