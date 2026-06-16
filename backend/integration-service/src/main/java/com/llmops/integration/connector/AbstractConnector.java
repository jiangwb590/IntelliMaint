package com.llmops.integration.connector;

import com.llmops.integration.dto.SyncResult;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 连接器抽象基类
 * 提供通用实现和模板方法
 */
@Slf4j
@Getter
public abstract class AbstractConnector implements Connector {

    protected String connectorId;
    protected String name;
    protected Map<String, Object> config;
    protected final AtomicReference<ConnectorStatus> status = new AtomicReference<>(ConnectorStatus.UNINITIALIZED);
    protected LocalDateTime lastSyncTime;
    protected String lastSyncError;

    @Override
    public boolean initialize(Map<String, Object> config) {
        try {
            status.set(ConnectorStatus.INITIALIZING);
            this.config = config;
            this.connectorId = (String) config.getOrDefault("connectorId", generateConnectorId());
            this.name = (String) config.getOrDefault("name", getType().name());
            
            // 子类实现具体初始化逻辑
            doInitialize(config);
            
            status.set(ConnectorStatus.READY);
            log.info("[Connector] {} initialized successfully, id={}", getType(), connectorId);
            return true;
        } catch (Exception e) {
            status.set(ConnectorStatus.ERROR);
            lastSyncError = e.getMessage();
            log.error("[Connector] {} initialization failed: {}", getType(), e.getMessage(), e);
            return false;
        }
    }

    @Override
    public boolean testConnection() {
        try {
            status.set(ConnectorStatus.CONNECTING);
            boolean result = doTestConnection();
            status.set(result ? ConnectorStatus.READY : ConnectorStatus.ERROR);
            log.info("[Connector] {} connection test: {}", getType(), result ? "SUCCESS" : "FAILED");
            return result;
        } catch (Exception e) {
            status.set(ConnectorStatus.ERROR);
            lastSyncError = e.getMessage();
            log.error("[Connector] {} connection test failed: {}", getType(), e.getMessage(), e);
            return false;
        }
    }

    @Override
    public SyncResult sync(SyncType syncType) {
        try {
            status.set(ConnectorStatus.SYNCING);
            long startTime = System.currentTimeMillis();
            
            SyncResult result = doSync(syncType);
            
            long duration = System.currentTimeMillis() - startTime;
            result.setDurationMs(duration);
            result.setConnectorId(connectorId);
            result.setConnectorType(getType().name());
            
            lastSyncTime = LocalDateTime.now();
            status.set(ConnectorStatus.READY);
            
            log.info("[Connector] {} sync completed: type={}, records={}, duration={}ms", 
                    getType(), syncType, result.getRecordCount(), duration);
            return result;
        } catch (Exception e) {
            status.set(ConnectorStatus.ERROR);
            lastSyncError = e.getMessage();
            log.error("[Connector] {} sync failed: {}", getType(), e.getMessage(), e);
            return SyncResult.failed(connectorId, getType().name(), e.getMessage());
        }
    }

    @Override
    public void shutdown() {
        try {
            doShutdown();
            status.set(ConnectorStatus.SHUTDOWN);
            log.info("[Connector] {} shutdown completed, id={}", getType(), connectorId);
        } catch (Exception e) {
            log.error("[Connector] {} shutdown failed: {}", getType(), e.getMessage(), e);
        }
    }

    @Override
    public ConnectorStatus getStatus() {
        return status.get();
    }

    /**
     * 子类实现具体初始化逻辑
     */
    protected abstract void doInitialize(Map<String, Object> config) throws Exception;

    /**
     * 子类实现具体连接测试逻辑
     */
    protected abstract boolean doTestConnection() throws Exception;

    /**
     * 子类实现具体同步逻辑
     */
    protected abstract SyncResult doSync(SyncType syncType) throws Exception;

    /**
     * 子类实现具体关闭逻辑
     */
    protected void doShutdown() throws Exception {
        // 默认空实现，子类可覆盖
    }

    /**
     * 生成连接器ID
     */
    protected String generateConnectorId() {
        return getType().name().toLowerCase() + "-" + System.currentTimeMillis();
    }
}
