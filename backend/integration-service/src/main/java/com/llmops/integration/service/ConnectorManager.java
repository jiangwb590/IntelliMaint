package com.llmops.integration.service;

import com.llmops.integration.adapter.*;
import com.llmops.integration.connector.Connector;
import com.llmops.integration.connector.ConnectorRegistry;
import com.llmops.integration.dto.SyncResult;
import com.llmops.integration.entity.IntegrationConfig;
import com.llmops.integration.repository.IntegrationConfigRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * 连接器管理服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConnectorManager {

    private final ConnectorRegistry registry;
    private final IntegrationConfigRepository configRepository;

    /**
     * 创建连接器
     */
    @Transactional
    public Connector createConnector(UUID workspaceId, IntegrationConfig config) {
        Connector connector = buildConnector(config.getConnectorType(), config.getConfig());
        
        if (connector.initialize(config.getConfig())) {
            String connectorId = config.getId().toString();
            registry.register(connectorId, connector);
            
            config.setStatus(IntegrationConfig.ConnectorStatus.ACTIVE);
            configRepository.save(config);
            
            log.info("[ConnectorManager] Connector created: id={}, type={}", 
                    connectorId, config.getConnectorType());
            return connector;
        } else {
            config.setStatus(IntegrationConfig.ConnectorStatus.ERROR);
            config.setErrorMessage("Failed to initialize connector");
            configRepository.save(config);
            throw new RuntimeException("Failed to initialize connector: " + config.getName());
        }
    }

    /**
     * 构建连接器实例
     */
    private Connector buildConnector(IntegrationConfig.ConnectorType type, Map<String, Object> config) {
        return switch (type) {
            case MES -> new MESConnector();
            case ERP -> new ERPConnector();
            case SCADA -> new SCADAConnector();
            case NOTIFY -> new NotifyConnector();
            case CMMS -> throw new UnsupportedOperationException("CMMS connector not implemented yet");
            case CUSTOM -> throw new UnsupportedOperationException("Custom connector requires implementation");
        };
    }

    /**
     * 删除连接器
     */
    @Transactional
    public void deleteConnector(UUID workspaceId, UUID connectorConfigId) {
        String connectorId = connectorConfigId.toString();
        registry.unregister(connectorId);
        
        configRepository.findById(connectorConfigId)
                .ifPresent(config -> {
                    config.setStatus(IntegrationConfig.ConnectorStatus.INACTIVE);
                    configRepository.save(config);
                });
        
        log.info("[ConnectorManager] Connector deleted: id={}", connectorConfigId);
    }

    /**
     * 测试连接
     */
    public boolean testConnection(UUID connectorConfigId) {
        return registry.getConnector(connectorConfigId.toString())
                .map(Connector::testConnection)
                .orElse(false);
    }

    /**
     * 手动触发同步
     */
    public SyncResult syncNow(UUID connectorConfigId, Connector.SyncType syncType) {
        return registry.getConnector(connectorConfigId.toString())
                .map(connector -> connector.sync(syncType))
                .orElse(SyncResult.failed(connectorConfigId.toString(), "UNKNOWN", "Connector not found"));
    }

    /**
     * 获取连接器状态
     */
    public Optional<Connector.ConnectorStatus> getConnectorStatus(UUID connectorConfigId) {
        return registry.getConnector(connectorConfigId.toString())
                .map(Connector::getStatus);
    }

    /**
     * 获取工作空间所有连接器
     */
    public List<Connector> getWorkspaceConnectors(UUID workspaceId) {
        List<IntegrationConfig> configs = configRepository.findByWorkspaceId(workspaceId);
        List<Connector> connectors = new ArrayList<>();
        
        for (IntegrationConfig config : configs) {
            registry.getConnector(config.getId().toString())
                    .ifPresent(connectors::add);
        }
        
        return connectors;
    }

    /**
     * 定时同步任务（每小时执行）
     */
    @Scheduled(cron = "0 0 * * * ?")
    public void scheduledSync() {
        log.info("[ConnectorManager] Starting scheduled sync...");
        
        List<IntegrationConfig> activeConfigs = configRepository.findByStatus(
                IntegrationConfig.ConnectorStatus.ACTIVE);
        
        for (IntegrationConfig config : activeConfigs) {
            try {
                registry.getConnector(config.getId().toString())
                        .ifPresent(connector -> {
                            SyncResult result = connector.sync(Connector.SyncType.INCREMENTAL);
                            log.info("[ConnectorManager] Scheduled sync completed: id={}, result={}", 
                                    config.getId(), result.isSuccess() ? "success" : "failed");
                        });
            } catch (Exception e) {
                log.error("[ConnectorManager] Scheduled sync failed for connector {}: {}", 
                        config.getId(), e.getMessage());
            }
        }
    }

    /**
     * 启动时加载所有活跃连接器
     */
    @Transactional
    public void loadActiveConnectors() {
        log.info("[ConnectorManager] Loading active connectors...");
        
        List<IntegrationConfig> activeConfigs = configRepository.findByStatus(
                IntegrationConfig.ConnectorStatus.ACTIVE);
        
        for (IntegrationConfig config : activeConfigs) {
            try {
                createConnector(config.getWorkspaceId(), config);
            } catch (Exception e) {
                log.error("[ConnectorManager] Failed to load connector {}: {}", 
                        config.getId(), e.getMessage());
            }
        }
        
        log.info("[ConnectorManager] Loaded {} connectors", registry.size());
    }

    /**
     * 获取注册表统计
     */
    public Map<String, Object> getRegistryStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalConnectors", registry.size());
        stats.put("countByType", registry.countByType());
        return stats;
    }
}
