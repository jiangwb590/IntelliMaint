package com.llmops.knowledge.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.knowledge.adapter.*;
import com.llmops.knowledge.adapter.config.*;
import com.llmops.knowledge.adapter.impl.*;
import com.llmops.knowledge.dto.AdapterConfigDTO;
import com.llmops.knowledge.entity.SensorAdapterConfigEntity;
import com.llmops.knowledge.repository.SensorAdapterConfigRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 数据源适配器配置服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdapterConfigService {

    private final SensorAdapterConfigRepository configRepository;
    private final AdapterManager adapterManager;
    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;
    private final ThreadPoolTaskScheduler taskScheduler;

    @PostConstruct
    public void init() {
        // 注册适配器工厂
        adapterManager.registerFactory(RestApiAdapter.TYPE, this::createRestApiAdapter);
        adapterManager.registerFactory(MqttAdapter.TYPE, this::createMqttAdapter);
        adapterManager.registerFactory(OpcUaAdapter.TYPE, this::createOpcUaAdapter);
        adapterManager.registerFactory(JdbcAdapter.TYPE, this::createJdbcAdapter);

        log.info("Registered adapter factories: {}", adapterManager.getSupportedTypes());

        // 加载并启动已启用的适配器
        loadAndStartEnabledAdapters();
    }

    /**
     * 创建适配器配置
     */
    @Transactional
    public AdapterConfigDTO createConfig(UUID workspaceId, AdapterConfigDTO dto) {
        SensorAdapterConfigEntity entity = new SensorAdapterConfigEntity();
        entity.setWorkspaceId(workspaceId);
        entity.setAdapterType(dto.getAdapterType());
        entity.setName(dto.getName());
        entity.setDescription(dto.getDescription());
        entity.setEnabled(dto.getEnabled());
        entity.setPollIntervalSeconds(dto.getPollIntervalSeconds());
        entity.setCreatedBy(dto.getCreatedBy());

        // 序列化配置详情
        entity.setConfigJson(serializeConfig(dto, workspaceId));

        entity = configRepository.save(entity);
        log.info("Created adapter config: id={}, type={}", entity.getId(), entity.getAdapterType());

        // 如果启用，则创建并启动适配器
        if (Boolean.TRUE.equals(entity.getEnabled())) {
            try {
                createAndStartAdapter(entity);
            } catch (AdapterException e) {
                log.error("Failed to start adapter: {}", entity.getId(), e);
                entity.setStatus("ERROR");
                entity.setLastError(e.getMessage());
                configRepository.save(entity);
            }
        }

        return toDTO(entity);
    }

    /**
     * 更新适配器配置
     */
    @Transactional
    public AdapterConfigDTO updateConfig(UUID id, AdapterConfigDTO dto) {
        SensorAdapterConfigEntity entity = configRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Config not found: " + id));

        entity.setName(dto.getName());
        entity.setDescription(dto.getDescription());
        entity.setEnabled(dto.getEnabled());
        entity.setPollIntervalSeconds(dto.getPollIntervalSeconds());
        entity.setConfigJson(serializeConfig(dto, entity.getWorkspaceId()));

        entity = configRepository.save(entity);

        // 重启适配器
        adapterManager.removeAdapter(id.toString());
        if (Boolean.TRUE.equals(entity.getEnabled())) {
            try {
                createAndStartAdapter(entity);
            } catch (AdapterException e) {
                log.error("Failed to restart adapter: {}", id, e);
                entity.setStatus("ERROR");
                entity.setLastError(e.getMessage());
                configRepository.save(entity);
            }
        }

        return toDTO(entity);
    }

    /**
     * 删除适配器配置
     */
    @Transactional
    public void deleteConfig(UUID id) {
        adapterManager.removeAdapter(id.toString());
        configRepository.deleteById(id);
        log.info("Deleted adapter config: id={}", id);
    }

    /**
     * 获取配置详情
     */
    public AdapterConfigDTO getConfig(UUID id) {
        SensorAdapterConfigEntity entity = configRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Config not found: " + id));
        return toDTO(entity);
    }

    /**
     * 获取工作空间下的所有配置
     */
    public List<AdapterConfigDTO> listConfigs(UUID workspaceId) {
        return configRepository.findByWorkspaceId(workspaceId).stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    /**
     * 启动适配器
     */
    public void startAdapter(UUID id) throws AdapterException {
        SensorAdapterConfigEntity entity = configRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Config not found: " + id));
        
        createAndStartAdapter(entity);
        
        entity.setEnabled(true);
        entity.setStatus("RUNNING");
        entity.setLastRunTime(LocalDateTime.now());
        configRepository.save(entity);
    }

    /**
     * 停止适配器
     */
    public void stopAdapter(UUID id) {
        adapterManager.stopAdapter(id.toString());
        
        configRepository.findById(id).ifPresent(entity -> {
            entity.setStatus("STOPPED");
            configRepository.save(entity);
        });
    }

    /**
     * 获取适配器状态
     */
    public Map<String, Object> getAdapterStatus(UUID id) {
        SensorDataAdapter<?> adapter = adapterManager.getAdapter(id.toString());
        if (adapter == null) {
            return Map.of("status", "NOT_FOUND");
        }

        return Map.of(
                "status", adapter.isRunning() ? "RUNNING" : "STOPPED",
                "health", adapter.healthCheck(),
                "statistics", adapter.getStatistics()
        );
    }

    /**
     * 获取所有适配器状态
     */
    public Map<String, Map<String, Object>> getAllAdapterStatus(UUID workspaceId) {
        Map<String, Map<String, Object>> result = new LinkedHashMap<>();
        
        configRepository.findByWorkspaceId(workspaceId).forEach(entity -> {
            result.put(entity.getId().toString(), getAdapterStatus(entity.getId()));
        });
        
        return result;
    }

    /**
     * 获取支持的适配器类型
     */
    public List<Map<String, Object>> getSupportedTypes() {
        return Arrays.asList(
                Map.of("type", RestApiAdapter.TYPE, "name", "REST API", 
                        "description", "通过HTTP请求获取数据"),
                Map.of("type", MqttAdapter.TYPE, "name", "MQTT", 
                        "description", "订阅MQTT主题接收数据"),
                Map.of("type", OpcUaAdapter.TYPE, "name", "OPC-UA", 
                        "description", "连接PLC/SCADA获取数据"),
                Map.of("type", JdbcAdapter.TYPE, "name", "JDBC数据库", 
                        "description", "从外部数据库轮询数据")
        );
    }

    // ==================== 私有方法 ====================

    private void loadAndStartEnabledAdapters() {
        List<SensorAdapterConfigEntity> enabledConfigs = configRepository.findByEnabledTrue();
        for (SensorAdapterConfigEntity entity : enabledConfigs) {
            try {
                createAndStartAdapter(entity);
            } catch (Exception e) {
                log.error("Failed to start adapter on startup: id={}", entity.getId(), e);
                entity.setStatus("ERROR");
                entity.setLastError(e.getMessage());
                configRepository.save(entity);
            }
        }
    }

    private void createAndStartAdapter(SensorAdapterConfigEntity entity) throws AdapterException {
        AdapterConfig config = deserializeConfig(entity);
        SensorDataAdapter<?> adapter = adapterManager.createAdapter(config);
        adapter.start();
        
        entity.setStatus("RUNNING");
        entity.setLastRunTime(LocalDateTime.now());
        configRepository.save(entity);
    }

    private SensorDataAdapter<?> createRestApiAdapter(AdapterConfig config) {
        RestApiAdapter adapter = new RestApiAdapter(restTemplate, objectMapper, taskScheduler);
        try {
            adapter.initialize((RestApiAdapterConfig) config);
        } catch (AdapterException e) {
            throw new RuntimeException(e);
        }
        return adapter;
    }

    private SensorDataAdapter<?> createMqttAdapter(AdapterConfig config) {
        MqttAdapter adapter = new MqttAdapter(objectMapper);
        try {
            adapter.initialize((MqttAdapterConfig) config);
        } catch (AdapterException e) {
            throw new RuntimeException(e);
        }
        return adapter;
    }

    private SensorDataAdapter<?> createOpcUaAdapter(AdapterConfig config) {
        OpcUaAdapter adapter = new OpcUaAdapter();
        try {
            adapter.initialize((OpcUaAdapterConfig) config);
        } catch (AdapterException e) {
            throw new RuntimeException(e);
        }
        return adapter;
    }

    private SensorDataAdapter<?> createJdbcAdapter(AdapterConfig config) {
        JdbcAdapter adapter = new JdbcAdapter(taskScheduler);
        try {
            adapter.initialize((JdbcAdapterConfig) config);
        } catch (AdapterException e) {
            throw new RuntimeException(e);
        }
        return adapter;
    }

    private String serializeConfig(AdapterConfigDTO dto, UUID workspaceId) {
        try {
            Map<String, Object> configMap = dto.getConfig() != null ? 
                    new HashMap<>(dto.getConfig()) : new HashMap<>();
            // 添加必要的字段
            configMap.put("configId", dto.getId());
            configMap.put("adapterType", dto.getAdapterType());
            configMap.put("name", dto.getName());
            configMap.put("workspaceId", workspaceId.toString());
            configMap.put("enabled", dto.getEnabled());
            configMap.put("pollIntervalSeconds", dto.getPollIntervalSeconds());
            return objectMapper.writeValueAsString(configMap);
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize config", e);
        }
    }

    private AdapterConfig deserializeConfig(SensorAdapterConfigEntity entity) {
        try {
            AdapterConfig config = switch (entity.getAdapterType()) {
                case RestApiAdapter.TYPE -> objectMapper.readValue(entity.getConfigJson(), RestApiAdapterConfig.class);
                case MqttAdapter.TYPE -> objectMapper.readValue(entity.getConfigJson(), MqttAdapterConfig.class);
                case OpcUaAdapter.TYPE -> objectMapper.readValue(entity.getConfigJson(), OpcUaAdapterConfig.class);
                case JdbcAdapter.TYPE -> objectMapper.readValue(entity.getConfigJson(), JdbcAdapterConfig.class);
                default -> throw new IllegalArgumentException("Unknown adapter type: " + entity.getAdapterType());
            };
            // 确保必要字段已设置
            if (config.getConfigId() == null) {
                config.setConfigId(entity.getId().toString());
            }
            if (config.getAdapterType() == null) {
                config.setAdapterType(entity.getAdapterType());
            }
            if (config.getWorkspaceId() == null) {
                config.setWorkspaceId(entity.getWorkspaceId().toString());
            }
            return config;
        } catch (Exception e) {
            throw new RuntimeException("Failed to deserialize config", e);
        }
    }

    private AdapterConfigDTO toDTO(SensorAdapterConfigEntity entity) {
        AdapterConfigDTO dto = new AdapterConfigDTO();
        dto.setId(entity.getId().toString());
        dto.setAdapterType(entity.getAdapterType());
        dto.setName(entity.getName());
        dto.setDescription(entity.getDescription());
        dto.setEnabled(entity.getEnabled());
        dto.setPollIntervalSeconds(entity.getPollIntervalSeconds());
        dto.setStatus(entity.getStatus());
        dto.setLastRunTime(entity.getLastRunTime());
        dto.setLastError(entity.getLastError());
        dto.setCreatedAt(entity.getCreatedAt());
        dto.setUpdatedAt(entity.getUpdatedAt());

        // 反序列化配置详情
        try {
            dto.setConfig(objectMapper.readValue(entity.getConfigJson(), Map.class));
        } catch (Exception e) {
            dto.setConfig(new HashMap<>());
        }

        return dto;
    }
}
