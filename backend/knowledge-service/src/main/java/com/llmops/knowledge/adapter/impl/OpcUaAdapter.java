package com.llmops.knowledge.adapter.impl;

import com.llmops.knowledge.adapter.AbstractSensorDataAdapter;
import com.llmops.knowledge.adapter.AdapterException;
import com.llmops.knowledge.adapter.AdapterHealthStatus;
import com.llmops.knowledge.adapter.config.OpcUaAdapterConfig;
import com.llmops.knowledge.dto.SensorDataDTO;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.milo.opcua.sdk.client.OpcUaClient;
import org.eclipse.milo.opcua.sdk.client.api.config.OpcUaClientConfigBuilder;
import org.eclipse.milo.opcua.sdk.client.api.identity.AnonymousProvider;
import org.eclipse.milo.opcua.sdk.client.api.identity.IdentityProvider;
import org.eclipse.milo.opcua.sdk.client.api.identity.UsernameProvider;
import org.eclipse.milo.opcua.sdk.client.api.subscriptions.UaMonitoredItem;
import org.eclipse.milo.opcua.sdk.client.api.subscriptions.UaSubscription;
import org.eclipse.milo.opcua.stack.core.AttributeId;
import org.eclipse.milo.opcua.stack.core.security.SecurityPolicy;
import org.eclipse.milo.opcua.stack.core.types.builtin.DataValue;
import org.eclipse.milo.opcua.stack.core.types.builtin.DateTime;
import org.eclipse.milo.opcua.stack.core.types.builtin.LocalizedText;
import org.eclipse.milo.opcua.stack.core.types.builtin.NodeId;
import org.eclipse.milo.opcua.stack.core.types.builtin.QualifiedName;
import org.eclipse.milo.opcua.stack.core.types.builtin.Variant;
import org.eclipse.milo.opcua.stack.core.types.builtin.unsigned.UInteger;
import org.eclipse.milo.opcua.stack.core.types.builtin.unsigned.UShort;
import org.eclipse.milo.opcua.stack.core.types.enumerated.MonitoringMode;
import org.eclipse.milo.opcua.stack.core.types.enumerated.TimestampsToReturn;
import org.eclipse.milo.opcua.stack.core.types.structured.MonitoredItemCreateRequest;
import org.eclipse.milo.opcua.stack.core.types.structured.MonitoringParameters;
import org.eclipse.milo.opcua.stack.core.types.structured.ReadValueId;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * OPC-UA适配器实现
 * 连接OPC-UA服务器（PLC/SCADA），订阅节点数据变化
 * 
 * 支持功能:
 * - 多节点订阅
 * - 安全策略(无/签名/加密)
 * - 匿名/用户名密码认证
 * - 节点ID到传感器映射
 */
@Slf4j
public class OpcUaAdapter extends AbstractSensorDataAdapter<OpcUaAdapterConfig> {

    public static final String TYPE = "OPC_UA";

    private OpcUaClient opcUaClient;
    private UaSubscription subscription;
    private final AtomicBoolean connected = new AtomicBoolean(false);
    private final Map<String, NodeContext> nodeContexts = new ConcurrentHashMap<>();

    public OpcUaAdapter() {
    }

    @Override
    public String getType() {
        return TYPE;
    }

    @Override
    public String getName() {
        return "OPC-UA适配器";
    }

    @Override
    public String getDescription() {
        return "连接OPC-UA服务器（PLC/SCADA），订阅节点数据变化";
    }

    @Override
    protected void doStart() throws Exception {
        log.info("Starting OPC-UA adapter: id={}, endpoint={}", 
                config.getConfigId(), config.getEndpointUrl());

        // 创建客户端
        createClient();

        // 连接服务器
        connect();

        // 创建订阅
        createSubscription();

        // 添加节点监控
        addMonitoredItems();

        connected.set(true);
        log.info("OPC-UA adapter started successfully: id={}", config.getConfigId());
    }

    @Override
    protected void doStop() {
        disconnect();
        log.info("OPC-UA adapter stopped: id={}", config.getConfigId());
    }

    /**
     * 创建OPC-UA客户端
     */
    private void createClient() throws Exception {
        // 应用名称
        String applicationName = config.getApplicationName() != null ? 
                config.getApplicationName() : "LLMOps-OPC-UA-Client";
        String applicationUri = config.getApplicationUri() != null ? 
                config.getApplicationUri() : "urn:llmops:opcua:client";

        // 安全策略
        SecurityPolicy securityPolicy = parseSecurityPolicy(config.getSecurityPolicy());
        
        // 认证提供者
        IdentityProvider identityProvider;
        if (config.getUsername() != null && !config.getUsername().isEmpty()) {
            identityProvider = new UsernameProvider(config.getUsername(), config.getPassword());
        } else {
            identityProvider = AnonymousProvider.INSTANCE;
        }

        final IdentityProvider finalIdentityProvider = identityProvider;
        final String finalApplicationName = applicationName;
        final String finalApplicationUri = applicationUri;

        // 创建客户端
        opcUaClient = OpcUaClient.create(
                config.getEndpointUrl(),
                endpoints -> endpoints.stream()
                        .filter(e -> securityPolicy.getUri().equals(e.getSecurityPolicyUri()))
                        .findFirst(),
                builder -> builder
                        .setApplicationName(LocalizedText.english(finalApplicationName))
                        .setApplicationUri(finalApplicationUri)
                        .setIdentityProvider(finalIdentityProvider)
                        .setRequestTimeout(UInteger.valueOf(5000))
                        .build()
        );
        
        log.debug("OPC-UA client created for endpoint: {}", config.getEndpointUrl());
    }

    /**
     * 解析安全策略
     */
    private SecurityPolicy parseSecurityPolicy(String policy) {
        if (policy == null) return SecurityPolicy.None;
        switch (policy.toUpperCase()) {
            case "BASIC128RSA15":
                return SecurityPolicy.Basic128Rsa15;
            case "BASIC256":
                return SecurityPolicy.Basic256;
            case "BASIC256SHA256":
                return SecurityPolicy.Basic256Sha256;
            case "AES128_SHA256_RSAOAEP":
                return SecurityPolicy.Aes128_Sha256_RsaOaep;
            case "AES256_SHA256_RSAPSS":
                return SecurityPolicy.Aes256_Sha256_RsaPss;
            default:
                return SecurityPolicy.None;
        }
    }

    /**
     * 连接到OPC-UA服务器
     */
    private void connect() throws Exception {
        log.info("Connecting to OPC-UA server: {}", config.getEndpointUrl());
        opcUaClient.connect().get();
        log.info("OPC-UA connected successfully");
    }

    /**
     * 断开连接
     */
    private void disconnect() {
        connected.set(false);
        
        if (subscription != null && opcUaClient != null) {
            try {
                opcUaClient.getSubscriptionManager()
                        .deleteSubscription(subscription.getSubscriptionId())
                        .get();
            } catch (Exception e) {
                log.warn("Failed to delete subscription: {}", e.getMessage());
            }
            subscription = null;
        }
        
        if (opcUaClient != null) {
            try {
                opcUaClient.disconnect().get();
            } catch (Exception e) {
                log.warn("Failed to disconnect: {}", e.getMessage());
            }
            opcUaClient = null;
        }
    }

    /**
     * 创建订阅
     */
    private void createSubscription() throws Exception {
        double publishingInterval = config.getPublishingInterval() != null ? 
                config.getPublishingInterval().doubleValue() : 1000.0;
        
        subscription = opcUaClient.getSubscriptionManager()
                .createSubscription(publishingInterval)
                .get();
        
        log.info("OPC-UA subscription created: interval={}ms", publishingInterval);
    }

    /**
     * 添加监控节点
     */
    private void addMonitoredItems() throws Exception {
        if (config.getNodeIds() == null || config.getNodeIds().length == 0) {
            log.warn("No node IDs configured");
            return;
        }

        List<MonitoredItemCreateRequest> requests = new ArrayList<>();
        int index = 0;
        
        for (String nodeIdStr : config.getNodeIds()) {
            NodeId nodeId = parseNodeId(nodeIdStr);
            if (nodeId != null) {
                // 存储节点上下文
                nodeContexts.put(nodeIdStr, new NodeContext(nodeIdStr, nodeId));

                // 创建监控请求
                double samplingInterval = config.getSamplingInterval() != null ? 
                        config.getSamplingInterval().doubleValue() : 500.0;
                UInteger queueSize = UInteger.valueOf(config.getQueueSize() != null ? 
                        config.getQueueSize() : 10);

                ReadValueId readValueId = new ReadValueId(
                        nodeId, 
                        AttributeId.Value.uid(), 
                        null, 
                        QualifiedName.NULL_VALUE);

                MonitoringParameters parameters = new MonitoringParameters(
                        UInteger.valueOf(++index),
                        samplingInterval,
                        null,
                        queueSize,
                        true);

                MonitoredItemCreateRequest request = new MonitoredItemCreateRequest(
                        readValueId,
                        MonitoringMode.Reporting,
                        parameters);

                requests.add(request);
                log.debug("Added monitored item: nodeId={}", nodeIdStr);
            }
        }

        if (requests.isEmpty()) {
            log.warn("No valid node IDs to monitor");
            return;
        }

        // 创建监控项
        List<UaMonitoredItem> monitoredItems = subscription.createMonitoredItems(
                TimestampsToReturn.Both,
                requests).get();

        // 设置数据变化回调
        for (UaMonitoredItem item : monitoredItems) {
            if (item.getStatusCode().isGood()) {
                final String nodeIdStr = item.getReadValueId().getNodeId().toString();
                item.setValueConsumer((monitoredItem, dataValue) -> {
                    onValueChange(nodeIdStr, dataValue);
                });
                log.info("Monitoring node: id={}, nodeId={}", 
                        item.getClientHandle(), nodeIdStr);
            } else {
                log.error("Failed to create monitored item: {}", item.getStatusCode());
            }
        }
    }

    /**
     * 解析节点ID
     * 支持格式: ns=2;s=Device1.Temperature 或 ns=2;i=1234
     */
    private NodeId parseNodeId(String nodeIdStr) {
        try {
            if (nodeIdStr == null || nodeIdStr.isEmpty()) {
                return null;
            }
            
            // 使用NodeId.parse解析标准格式
            if (nodeIdStr.startsWith("ns=")) {
                String[] parts = nodeIdStr.split(";");
                UShort namespaceIndex = UShort.valueOf(0);
                String identifier = null;
                boolean isStringId = true;

                for (String part : parts) {
                    part = part.trim();
                    if (part.startsWith("ns=")) {
                        namespaceIndex = UShort.valueOf(part.substring(3));
                    } else if (part.startsWith("s=")) {
                        identifier = part.substring(2);
                        isStringId = true;
                    } else if (part.startsWith("i=")) {
                        identifier = part.substring(2);
                        isStringId = false;
                    }
                }

                if (identifier != null) {
                    if (isStringId) {
                        return new NodeId(namespaceIndex, identifier);
                    } else {
                        return new NodeId(namespaceIndex, UInteger.valueOf(identifier));
                    }
                }
            }
            
            // 尝试作为字符串节点ID解析
            return new NodeId(UShort.valueOf(0), nodeIdStr);
        } catch (Exception e) {
            log.error("Failed to parse node ID: {}", nodeIdStr, e);
            return null;
        }
    }

    /**
     * 节点值变化回调
     */
    private void onValueChange(String nodeIdStr, DataValue dataValue) {
        try {
            NodeContext context = nodeContexts.get(nodeIdStr);
            if (context == null) {
                context = new NodeContext(nodeIdStr, parseNodeId(nodeIdStr));
            }
            
            if (dataValue.getValue() != null) {
                SensorDataDTO dto = mapToSensorData(context, dataValue);
                if (dto != null) {
                    dto.setDataSource("OPC-UA");
                    List<SensorDataDTO> dataList = Collections.singletonList(dto);
                    UUID workspaceId = UUID.fromString(config.getWorkspaceId());
                    processData(workspaceId, dataList);
                }
            }
        } catch (Exception e) {
            log.error("Error processing OPC-UA value change: {}", e.getMessage(), e);
        }
    }

    /**
     * 映射OPC-UA数据到SensorDataDTO
     */
    private SensorDataDTO mapToSensorData(NodeContext context, DataValue dataValue) {
        SensorDataDTO dto = new SensorDataDTO();
        
        // 节点ID映射
        dto.setSensorCode(context.nodeIdStr);
        
        // 从节点ID提取设备编码和传感器类型
        String nodeIdStr = context.nodeIdStr;
        if (nodeIdStr.contains(".")) {
            String[] parts = nodeIdStr.split("\\.");
            if (parts.length >= 2) {
                dto.setEquipmentCode(parts[0].replaceAll(".*[=:]", ""));
                dto.setSensorType(inferSensorType(parts[parts.length - 1]));
            }
        }

        // 应用映射规则（如果有）
        if (config.getMappingRules() != null && !config.getMappingRules().isEmpty()) {
            applyMappingRules(dto, context.nodeIdStr);
        }

        // 提取值
        Variant variant = dataValue.getValue();
        Object value = variant.getValue();
        if (value instanceof Number) {
            dto.setValue(((Number) value).doubleValue());
        } else if (value != null) {
            try {
                dto.setValue(Double.parseDouble(value.toString()));
            } catch (NumberFormatException e) {
                log.warn("Cannot convert value to double: {}", value);
                return null;
            }
        }

        // 提取时间戳
        DateTime sourceTime = dataValue.getSourceTime();
        if (sourceTime != null) {
            dto.setTimestamp(sourceTime.getJavaDate().toInstant()
                    .atZone(java.time.ZoneId.systemDefault())
                    .toLocalDateTime());
        } else {
            dto.setTimestamp(LocalDateTime.now());
        }

        return dto;
    }

    /**
     * 推断传感器类型
     */
    private String inferSensorType(String name) {
        String lowerName = name.toLowerCase();
        if (lowerName.contains("temp")) return "TEMPERATURE";
        if (lowerName.contains("pressure") || lowerName.contains("press")) return "PRESSURE";
        if (lowerName.contains("vibration") || lowerName.contains("vib")) return "VIBRATION";
        if (lowerName.contains("voltage") || lowerName.contains("volt")) return "VOLTAGE";
        if (lowerName.contains("current") || lowerName.contains("amp")) return "CURRENT";
        if (lowerName.contains("speed") || lowerName.contains("rpm")) return "SPEED";
        if (lowerName.contains("flow")) return "FLOW";
        if (lowerName.contains("level")) return "LEVEL";
        return name.toUpperCase();
    }

    /**
     * 应用映射规则
     * 格式: nodeId1->equipmentCode1:sensorType1,nodeId2->equipmentCode2:sensorType2
     */
    private void applyMappingRules(SensorDataDTO dto, String nodeIdStr) {
        try {
            String[] rules = config.getMappingRules().split(",");
            for (String rule : rules) {
                String[] parts = rule.split("->");
                if (parts.length == 2 && parts[0].trim().equals(nodeIdStr)) {
                    String[] mapping = parts[1].trim().split(":");
                    if (mapping.length >= 1) {
                        dto.setEquipmentCode(mapping[0].trim());
                    }
                    if (mapping.length >= 2) {
                        dto.setSensorType(mapping[1].trim().toUpperCase());
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to apply mapping rules: {}", e.getMessage());
        }
    }

    @Override
    public List<SensorDataDTO> pull() throws AdapterException {
        if (opcUaClient == null || !connected.get()) {
            throw new AdapterException(config.getConfigId(), TYPE, "Not connected to OPC-UA server");
        }

        List<SensorDataDTO> result = new ArrayList<>();
        
        try {
            for (String nodeIdStr : config.getNodeIds()) {
                NodeId nodeId = parseNodeId(nodeIdStr);
                if (nodeId != null) {
                    DataValue dataValue = opcUaClient.readValue(
                            0.0, 
                            TimestampsToReturn.Both, 
                            nodeId).get();
                    
                    NodeContext context = nodeContexts.get(nodeIdStr);
                    if (context == null) {
                        context = new NodeContext(nodeIdStr, nodeId);
                    }
                    
                    SensorDataDTO dto = mapToSensorData(context, dataValue);
                    if (dto != null) {
                        result.add(dto);
                    }
                }
            }
        } catch (Exception e) {
            throw new AdapterException(config.getConfigId(), TYPE, "Failed to read nodes", e);
        }
        
        return result;
    }

    @Override
    protected AdapterHealthStatus doHealthCheck() {
        if (opcUaClient == null) {
            return AdapterHealthStatus.unhealthy("OPC-UA client not initialized");
        }

        if (connected.get()) {
            return AdapterHealthStatus.healthy();
        } else {
            return AdapterHealthStatus.unhealthy("OPC-UA not connected");
        }
    }

    /**
     * 节点上下文
     */
    private static class NodeContext {
        final String nodeIdStr;
        final NodeId nodeId;

        NodeContext(String nodeIdStr, NodeId nodeId) {
            this.nodeIdStr = nodeIdStr;
            this.nodeId = nodeId;
        }
    }
}
