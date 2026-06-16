package com.llmops.knowledge.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.knowledge.adapter.config.AdapterConfig;
import com.llmops.knowledge.dto.SensorDataDTO;
import com.llmops.knowledge.service.SensorDataService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 适配器管理器
 * 负责适配器的注册、启动、停止、健康检查等生命周期管理
 */
@Slf4j
@Component
public class AdapterManager implements SensorDataHandler {

    private final Map<String, SensorDataAdapter<?>> adapters = new ConcurrentHashMap<>();
    private final Map<String, AdapterFactory> factories = new ConcurrentHashMap<>();
    private final SensorDataService sensorDataService;
    private final ObjectMapper objectMapper;

    public AdapterManager(SensorDataService sensorDataService, ObjectMapper objectMapper) {
        this.sensorDataService = sensorDataService;
        this.objectMapper = objectMapper;
    }

    /**
     * 注册适配器工厂
     */
    public void registerFactory(String type, AdapterFactory factory) {
        factories.put(type, factory);
        log.info("Registered adapter factory: type={}", type);
    }

    /**
     * 创建并注册适配器
     */
    public SensorDataAdapter<?> createAdapter(AdapterConfig config) throws AdapterException {
        String type = config.getAdapterType();
        AdapterFactory factory = factories.get(type);
        
        if (factory == null) {
            throw new AdapterException("Unknown adapter type: " + type);
        }

        SensorDataAdapter<?> adapter = factory.create(config);
        adapter.setDataHandler(this);
        adapters.put(config.getConfigId(), adapter);
        
        log.info("Created adapter: id={}, type={}", config.getConfigId(), type);
        return adapter;
    }

    /**
     * 启动适配器
     */
    public void startAdapter(String adapterId) throws AdapterException {
        SensorDataAdapter<?> adapter = adapters.get(adapterId);
        if (adapter == null) {
            throw new AdapterException("Adapter not found: " + adapterId);
        }
        adapter.start();
        log.info("Started adapter: id={}", adapterId);
    }

    /**
     * 停止适配器
     */
    public void stopAdapter(String adapterId) {
        SensorDataAdapter<?> adapter = adapters.get(adapterId);
        if (adapter != null) {
            adapter.stop();
            log.info("Stopped adapter: id={}", adapterId);
        }
    }

    /**
     * 移除适配器
     */
    public void removeAdapter(String adapterId) {
        SensorDataAdapter<?> adapter = adapters.remove(adapterId);
        if (adapter != null) {
            adapter.stop();
            log.info("Removed adapter: id={}", adapterId);
        }
    }

    /**
     * 获取适配器
     */
    public SensorDataAdapter<?> getAdapter(String adapterId) {
        return adapters.get(adapterId);
    }

    /**
     * 获取所有适配器
     */
    public Collection<SensorDataAdapter<?>> getAllAdapters() {
        return adapters.values();
    }

    /**
     * 启动所有适配器
     */
    public void startAll() {
        adapters.forEach((id, adapter) -> {
            try {
                if (adapter.getConfig().getEnabled()) {
                    adapter.start();
                }
            } catch (AdapterException e) {
                log.error("Failed to start adapter: id={}", id, e);
            }
        });
    }

    /**
     * 停止所有适配器
     */
    public void stopAll() {
        adapters.forEach((id, adapter) -> adapter.stop());
    }

    /**
     * 健康检查所有适配器
     */
    public Map<String, AdapterHealthStatus> healthCheckAll() {
        Map<String, AdapterHealthStatus> results = new HashMap<>();
        adapters.forEach((id, adapter) -> results.put(id, adapter.healthCheck()));
        return results;
    }

    /**
     * 获取所有适配器统计信息
     */
    public Map<String, AdapterStatistics> getAllStatistics() {
        Map<String, AdapterStatistics> results = new HashMap<>();
        adapters.forEach((id, adapter) -> results.put(id, adapter.getStatistics()));
        return results;
    }

    /**
     * 手动触发数据拉取
     */
    public List<SensorDataDTO> pullData(String adapterId) throws AdapterException {
        SensorDataAdapter<?> adapter = adapters.get(adapterId);
        if (adapter == null) {
            throw new AdapterException("Adapter not found: " + adapterId);
        }
        return adapter.pull();
    }

    @Override
    public void handle(UUID workspaceId, List<SensorDataDTO> dataList) {
        // 处理适配器接收到的数据
        for (SensorDataDTO dto : dataList) {
            try {
                sensorDataService.receiveSensorData(workspaceId, dto);
            } catch (Exception e) {
                log.error("Failed to handle sensor data: {}", dto, e);
            }
        }
    }

    /**
     * 获取支持的适配器类型
     */
    public Set<String> getSupportedTypes() {
        return factories.keySet();
    }
}
