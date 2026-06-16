package com.llmops.knowledge.adapter.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.xml.XmlMapper;
import com.llmops.knowledge.adapter.AbstractSensorDataAdapter;
import com.llmops.knowledge.adapter.AdapterException;
import com.llmops.knowledge.adapter.AdapterHealthStatus;
import com.llmops.knowledge.adapter.config.MqttAdapterConfig;
import com.llmops.knowledge.dto.SensorDataDTO;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.*;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * MQTT适配器实现
 * 订阅MQTT Broker接收实时传感器数据
 * 
 * 支持功能:
 * - 多主题订阅
 * - QoS 0/1/2
 * - SSL/TLS加密
 * - 自动重连
 * - 多种消息格式(JSON/XML/CSV/自定义)
 * - 主题到设备映射
 */
@Slf4j
public class MqttAdapter extends AbstractSensorDataAdapter<MqttAdapterConfig> implements MqttCallbackExtended {

    public static final String TYPE = "MQTT";

    private final ObjectMapper objectMapper;
    private final XmlMapper xmlMapper;
    private MqttClient mqttClient;
    private MqttConnectOptions connectOptions;
    private final AtomicBoolean connected = new AtomicBoolean(false);
    private final AtomicBoolean reconnecting = new AtomicBoolean(false);
    private volatile long lastMessageTime = 0;

    public MqttAdapter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.xmlMapper = new XmlMapper();
    }

    @Override
    public String getType() {
        return TYPE;
    }

    @Override
    public String getName() {
        return "MQTT适配器";
    }

    @Override
    public String getDescription() {
        return "订阅MQTT Broker接收实时传感器数据，支持JSON/XML/CSV格式";
    }

    @Override
    protected void doStart() throws Exception {
        // 初始化连接选项
        initConnectOptions();

        // 创建客户端
        createClient();

        // 设置回调
        mqttClient.setCallback(this);

        // 连接
        connect();

        // 订阅主题
        subscribe();

        log.info("MQTT adapter started: id={}, broker={}, topics={}", 
                config.getConfigId(), config.getBrokerUrl(), Arrays.toString(config.getTopics()));
    }

    @Override
    protected void doStop() {
        disconnect();
        log.info("MQTT adapter stopped: id={}", config.getConfigId());
    }

    /**
     * 初始化连接选项
     */
    private void initConnectOptions() {
        connectOptions = new MqttConnectOptions();
        
        // 基本配置
        connectOptions.setCleanSession(config.getCleanSession() != null ? config.getCleanSession() : true);
        connectOptions.setConnectionTimeout(config.getConnectionTimeout() != null ? config.getConnectionTimeout() : 30);
        connectOptions.setKeepAliveInterval(config.getKeepAliveInterval() != null ? config.getKeepAliveInterval() : 60);
        connectOptions.setAutomaticReconnect(true); // 启用自动重连
        connectOptions.setMaxReconnectDelay(60000); // 最大重连间隔60秒
        
        // 认证配置
        if (config.getUsername() != null && !config.getUsername().isEmpty()) {
            connectOptions.setUserName(config.getUsername());
        }
        if (config.getPassword() != null && !config.getPassword().isEmpty()) {
            connectOptions.setPassword(config.getPassword().toCharArray());
        }
        
        // SSL/TLS配置
        if (Boolean.TRUE.equals(config.getSslEnabled())) {
            // TODO: 实现SSL证书配置
            Properties sslProps = new Properties();
            sslProps.setProperty("com.ibm.ssl.protocol", "TLSv1.2");
            connectOptions.setSSLProperties(sslProps);
        }
    }

    /**
     * 创建MQTT客户端
     */
    private void createClient() throws MqttException {
        String clientId = config.getClientId();
        if (clientId == null || clientId.isEmpty()) {
            clientId = "llmops-" + config.getConfigId() + "-" + System.currentTimeMillis();
        }
        
        mqttClient = new MqttClient(config.getBrokerUrl(), clientId, new MemoryPersistence());
        log.debug("MQTT client created: clientId={}", clientId);
    }

    /**
     * 连接到Broker
     */
    private void connect() throws MqttException {
        log.info("Connecting to MQTT broker: {}", config.getBrokerUrl());
        mqttClient.connect(connectOptions);
        connected.set(true);
        log.info("MQTT connected successfully");
    }

    /**
     * 断开连接
     */
    private void disconnect() {
        if (mqttClient != null) {
            try {
                if (mqttClient.isConnected()) {
                    mqttClient.disconnect();
                }
                mqttClient.close();
            } catch (MqttException e) {
                log.error("Error disconnecting MQTT client: {}", e.getMessage());
            }
        }
        connected.set(false);
        mqttClient = null;
    }

    /**
     * 订阅主题
     */
    private void subscribe() throws MqttException {
        int qos = config.getQos() != null ? config.getQos() : 1;
        
        for (String topic : config.getTopics()) {
            if (topic != null && !topic.trim().isEmpty()) {
                mqttClient.subscribe(topic.trim(), qos);
                log.info("MQTT subscribed: topic={}, qos={}", topic.trim(), qos);
            }
        }
    }

    // ==================== MqttCallbackExtended 接口实现 ====================

    @Override
    public void connectComplete(boolean reconnect, String serverURI) {
        connected.set(true);
        reconnecting.set(false);
        log.info("MQTT connection established: reconnect={}, server={}", reconnect, serverURI);
        
        // 重连后重新订阅
        if (reconnect) {
            try {
                subscribe();
            } catch (MqttException e) {
                log.error("Failed to resubscribe after reconnect: {}", e.getMessage());
            }
        }
    }

    @Override
    public void connectionLost(Throwable cause) {
        connected.set(false);
        log.error("MQTT connection lost: {}", cause.getMessage());
        
        // 自动重连由Paho库处理，这里只记录日志
        if (!reconnecting.getAndSet(true)) {
            log.info("MQTT will attempt automatic reconnection...");
        }
    }

    @Override
    public void messageArrived(String topic, MqttMessage message) throws Exception {
        try {
            lastMessageTime = System.currentTimeMillis();
            String payload = new String(message.getPayload());
            log.debug("MQTT message received: topic={}, payload={}", topic, 
                    payload.length() > 200 ? payload.substring(0, 200) + "..." : payload);

            // 解析消息
            SensorDataDTO dto = parseMessage(payload, topic);
            if (dto != null) {
                // 设置数据来源
                dto.setDataSource("MQTT");
                
                List<SensorDataDTO> dataList = Collections.singletonList(dto);
                UUID workspaceId = UUID.fromString(config.getWorkspaceId());
                processData(workspaceId, dataList);
            }
        } catch (Exception e) {
            log.error("Failed to process MQTT message: topic={}, error={}", topic, e.getMessage(), e);
        }
    }

    @Override
    public void deliveryComplete(IMqttDeliveryToken token) {
        // 此适配器是订阅者，不需要处理发布确认
    }

    // ==================== 消息解析 ====================

    /**
     * 解析MQTT消息
     */
    private SensorDataDTO parseMessage(String payload, String topic) {
        if (payload == null || payload.isEmpty()) {
            return null;
        }

        String format = config.getMessageFormat() != null ? 
                config.getMessageFormat().toUpperCase() : "JSON";

        try {
            return switch (format) {
                case "JSON" -> parseJsonMessage(payload, topic);
                case "XML" -> parseXmlMessage(payload, topic);
                case "CSV" -> parseCsvMessage(payload, topic);
                case "CUSTOM" -> parseCustomMessage(payload, topic);
                default -> parseJsonMessage(payload, topic);
            };
        } catch (Exception e) {
            log.error("Failed to parse message: format={}, error={}", format, e.getMessage());
            return null;
        }
    }

    /**
     * 解析JSON格式消息
     */
    private SensorDataDTO parseJsonMessage(String payload, String topic) throws Exception {
        JsonNode node = objectMapper.readTree(payload);
        SensorDataDTO dto = new SensorDataDTO();
        
        // 从主题提取设备信息（如果配置了主题规则）
        extractFromTopic(dto, topic);
        
        // 解析JSON字段
        dto.setEquipmentId(getTextValue(node, "equipmentId", "device_id", "deviceId"));
        dto.setEquipmentCode(getTextValue(node, "equipmentCode", "device_code", "deviceCode", "device"));
        dto.setSensorType(getTextValue(node, "sensorType", "type", "sensor_type"));
        dto.setSensorCode(getTextValue(node, "sensorCode", "sensor_code", "sensorId"));
        dto.setSensorName(getTextValue(node, "sensorName", "name", "sensor_name"));
        dto.setValue(getDoubleValue(node, "value", "val", "reading"));
        dto.setUnit(getTextValue(node, "unit", "uom"));
        dto.setThresholdMin(getDoubleValue(node, "thresholdMin", "min", "lower_limit"));
        dto.setThresholdMax(getDoubleValue(node, "thresholdMax", "max", "upper_limit"));
        dto.setTimestamp(getDateTimeValue(node, "timestamp", "time", "ts"));

        return dto;
    }

    /**
     * 解析XML格式消息
     */
    private SensorDataDTO parseXmlMessage(String payload, String topic) throws Exception {
        JsonNode node = xmlMapper.readTree(payload);
        SensorDataDTO dto = new SensorDataDTO();
        
        extractFromTopic(dto, topic);
        
        dto.setEquipmentCode(getTextValue(node, "equipmentCode", "EquipmentCode"));
        dto.setSensorType(getTextValue(node, "sensorType", "SensorType"));
        dto.setValue(getDoubleValue(node, "value", "Value"));
        dto.setUnit(getTextValue(node, "unit", "Unit"));
        dto.setTimestamp(getDateTimeValue(node, "timestamp", "Timestamp"));
        
        return dto;
    }

    /**
     * 解析CSV格式消息
     * 格式: equipmentCode,sensorType,value,unit,timestamp
     */
    private SensorDataDTO parseCsvMessage(String payload, String topic) {
        String[] parts = payload.split(",");
        if (parts.length < 3) {
            log.warn("Invalid CSV format, expected at least 3 fields: {}", payload);
            return null;
        }

        SensorDataDTO dto = new SensorDataDTO();
        extractFromTopic(dto, topic);
        
        dto.setEquipmentCode(parts[0].trim());
        dto.setSensorType(parts[1].trim());
        dto.setValue(parseDouble(parts[2].trim()));
        
        if (parts.length > 3) dto.setUnit(parts[3].trim());
        if (parts.length > 4) dto.setTimestamp(parseDateTime(parts[4].trim()));
        
        return dto;
    }

    /**
     * 解析自定义格式消息
     */
    private SensorDataDTO parseCustomMessage(String payload, String topic) {
        // 自定义解析规则格式: field1=regex1,field2=regex2
        if (config.getParseRules() == null || config.getParseRules().isEmpty()) {
            log.warn("No custom parse rules defined");
            return null;
        }

        SensorDataDTO dto = new SensorDataDTO();
        extractFromTopic(dto, topic);
        
        try {
            String[] rules = config.getParseRules().split(",");
            for (String rule : rules) {
                String[] parts = rule.split(":", 2);
                if (parts.length == 2) {
                    String field = parts[0].trim();
                    String pattern = parts[1].trim();
                    java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
                    java.util.regex.Matcher m = p.matcher(payload);
                    if (m.find()) {
                        String value = m.groupCount() > 0 ? m.group(1) : m.group();
                        setFieldValue(dto, field, value);
                    }
                }
            }
        } catch (Exception e) {
            log.error("Failed to apply custom parse rules: {}", e.getMessage());
        }
        
        return dto;
    }

    /**
     * 从主题提取设备信息
     * 支持主题格式: workshop/{equipmentCode}/sensors/{sensorType}
     */
    private void extractFromTopic(SensorDataDTO dto, String topic) {
        if (topic == null) return;
        
        String[] parts = topic.split("/");
        // 尝试从主题提取设备编码
        if (parts.length >= 2) {
            // 最后一个部分作为传感器类型
            dto.setSensorType(parts[parts.length - 1].toUpperCase());
            // 倒数第二个部分作为设备编码
            if (dto.getEquipmentCode() == null) {
                dto.setEquipmentCode(parts[parts.length - 2]);
            }
        }
    }

    private void setFieldValue(SensorDataDTO dto, String field, String value) {
        switch (field.toLowerCase()) {
            case "equipmentid" -> dto.setEquipmentId(value);
            case "equipmentcode" -> dto.setEquipmentCode(value);
            case "sensorcode" -> dto.setSensorCode(value);
            case "sensorname" -> dto.setSensorName(value);
            case "sensortype" -> dto.setSensorType(value);
            case "value" -> dto.setValue(parseDouble(value));
            case "unit" -> dto.setUnit(value);
            case "timestamp" -> dto.setTimestamp(parseDateTime(value));
        }
    }

    // ==================== 工具方法 ====================

    private String getTextValue(JsonNode node, String... fieldNames) {
        for (String name : fieldNames) {
            if (node.has(name) && !node.get(name).isNull()) {
                return node.get(name).asText();
            }
        }
        return null;
    }

    private Double getDoubleValue(JsonNode node, String... fieldNames) {
        for (String name : fieldNames) {
            if (node.has(name) && !node.get(name).isNull()) {
                return node.get(name).asDouble();
            }
        }
        return null;
    }

    private LocalDateTime getDateTimeValue(JsonNode node, String... fieldNames) {
        String text = getTextValue(node, fieldNames);
        return parseDateTime(text);
    }

    private Double parseDouble(String value) {
        if (value == null || value.isEmpty()) return null;
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private LocalDateTime parseDateTime(String text) {
        if (text == null) return null;
        try {
            if (text.contains("T")) {
                return LocalDateTime.parse(text.replace("Z", "").replace("+00:00", ""));
            }
            if (text.matches("\\d+")) {
                long timestamp = Long.parseLong(text);
                if (timestamp > 1e12) {
                    return LocalDateTime.ofEpochSecond(timestamp / 1000, 0, java.time.ZoneOffset.UTC);
                } else {
                    return LocalDateTime.ofEpochSecond(timestamp, 0, java.time.ZoneOffset.UTC);
                }
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    // ==================== 健康检查 ====================

    @Override
    protected AdapterHealthStatus doHealthCheck() {
        if (mqttClient == null) {
            return AdapterHealthStatus.unhealthy("MQTT client not initialized");
        }

        if (mqttClient.isConnected()) {
            long secondsSinceLastMessage = (System.currentTimeMillis() - lastMessageTime) / 1000;
            return AdapterHealthStatus.builder()
                    .status(AdapterHealthStatus.Status.UP)
                    .connected(true)
                    .details(String.format("Connected, last message %ds ago", secondsSinceLastMessage))
                    .build();
        } else {
            return AdapterHealthStatus.unhealthy("MQTT not connected");
        }
    }
}