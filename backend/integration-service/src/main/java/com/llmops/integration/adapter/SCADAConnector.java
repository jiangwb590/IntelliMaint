package com.llmops.integration.adapter;

import com.llmops.integration.connector.AbstractConnector;
import com.llmops.integration.connector.Connector;
import com.llmops.integration.dto.SyncResult;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.*;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * SCADA/PLC 连接器
 * 支持 MQTT 协议接入设备实时数据
 */
@Slf4j
public class SCADAConnector extends AbstractConnector implements MqttCallback {

    private MqttAsyncClient mqttClient;
    private String brokerUrl;
    private String clientId;
    private String username;
    private String password;
    private String[] subscribeTopics;
    
    private final Map<String, Object> latestData = new ConcurrentHashMap<>();
    private final AtomicInteger messageCount = new AtomicInteger(0);
    private final AtomicInteger errorCount = new AtomicInteger(0);

    @Override
    public ConnectorType getType() {
        return ConnectorType.SCADA;
    }

    @Override
    protected void doInitialize(Map<String, Object> config) throws Exception {
        this.brokerUrl = (String) config.get("brokerUrl");
        this.clientId = (String) config.getOrDefault("clientId", "llmops-scada-" + System.currentTimeMillis());
        this.username = (String) config.get("username");
        this.password = (String) config.get("password");
        
        String topics = (String) config.get("topics");
        this.subscribeTopics = topics != null ? topics.split(",") : new String[]{"device/#"};

        if (brokerUrl == null || brokerUrl.isEmpty()) {
            throw new IllegalArgumentException("MQTT brokerUrl is required");
        }

        connect();
        log.info("[SCADAConnector] Initialized with broker={}, topics={}", brokerUrl, String.join(",", subscribeTopics));
    }

    private void connect() throws Exception {
        mqttClient = new MqttAsyncClient(brokerUrl, clientId);
        
        MqttConnectOptions options = new MqttConnectOptions();
        options.setCleanSession(true);
        options.setAutomaticReconnect(true);
        options.setConnectionTimeout(30);
        options.setKeepAliveInterval(60);
        
        if (username != null && !username.isEmpty()) {
            options.setUserName(username);
        }
        if (password != null && !password.isEmpty()) {
            options.setPassword(password.toCharArray());
        }

        mqttClient.setCallback(this);
        
        IMqttToken token = mqttClient.connect(options);
        token.waitForCompletion();
        
        // 订阅主题
        for (String topic : subscribeTopics) {
            mqttClient.subscribe(topic.trim(), 1);
            log.info("[SCADAConnector] Subscribed to topic: {}", topic.trim());
        }
    }

    @Override
    protected boolean doTestConnection() throws Exception {
        if (mqttClient == null || !mqttClient.isConnected()) {
            return false;
        }
        
        // 发布测试消息
        String testTopic = "llmops/test";
        MqttMessage testMessage = new MqttMessage("ping".getBytes());
        testMessage.setQos(1);
        
        try {
            mqttClient.publish(testTopic, testMessage);
            return true;
        } catch (Exception e) {
            log.warn("[SCADAConnector] Test connection failed: {}", e.getMessage());
            return false;
        }
    }

    @Override
    protected SyncResult doSync(SyncType syncType) throws Exception {
        // SCADA 数据是实时推送，同步操作返回当前缓存的数据统计
        int count = messageCount.get();
        int errors = errorCount.get();
        
        return SyncResult.builder()
                .success(errors == 0)
                .recordCount(count)
                .errorCount(errors)
                .build();
    }

    @Override
    protected void doShutdown() throws Exception {
        if (mqttClient != null && mqttClient.isConnected()) {
            // 取消订阅
            for (String topic : subscribeTopics) {
                mqttClient.unsubscribe(topic.trim());
            }
            mqttClient.disconnect();
            mqttClient.close();
        }
        log.info("[SCADAConnector] Shutdown completed");
    }

    // ================== MQTT Callback 实现 ==================

    @Override
    public void connectionLost(Throwable cause) {
        log.error("[SCADAConnector] Connection lost: {}", cause.getMessage());
        status.set(ConnectorStatus.ERROR);
    }

    @Override
    public void messageArrived(String topic, MqttMessage message) {
        try {
            String payload = new String(message.getPayload());
            log.debug("[SCADAConnector] Message received: topic={}, payload={}", topic, payload);
            
            // 缓存最新数据
            latestData.put(topic, payload);
            messageCount.incrementAndGet();
            
            // TODO: 处理设备数据，发送到 knowledge-service 或 workflow-service
            processDeviceData(topic, payload);
            
        } catch (Exception e) {
            log.error("[SCADAConnector] Error processing message: {}", e.getMessage(), e);
            errorCount.incrementAndGet();
        }
    }

    @Override
    public void deliveryComplete(IMqttDeliveryToken token) {
        log.debug("[SCADAConnector] Message delivery complete: {}", token.getMessageId());
    }

    // ================== 业务方法 ==================

    /**
     * 处理设备数据
     */
    private void processDeviceData(String topic, String payload) {
        // 解析设备数据
        // topic 格式: device/{deviceId}/data 或 device/{deviceId}/alarm
        String[] parts = topic.split("/");
        if (parts.length >= 3) {
            String deviceId = parts[1];
            String dataType = parts[2];
            
            switch (dataType) {
                case "data":
                    handleDeviceData(deviceId, payload);
                    break;
                case "alarm":
                    handleDeviceAlarm(deviceId, payload);
                    break;
                default:
                    log.warn("[SCADAConnector] Unknown data type: {}", dataType);
            }
        }
    }

    /**
     * 处理设备运行数据
     */
    private void handleDeviceData(String deviceId, String payload) {
        log.info("[SCADAConnector] Device data: deviceId={}, payload={}", deviceId, payload);
        // TODO: 存储到时序数据库或触发预测性维护模型
    }

    /**
     * 处理设备告警
     */
    private void handleDeviceAlarm(String deviceId, String payload) {
        log.warn("[SCADAConnector] Device alarm: deviceId={}, payload={}", deviceId, payload);
        // TODO: 触发故障诊断工作流
    }

    /**
     * 获取设备最新数据
     */
    public Object getLatestData(String deviceId) {
        return latestData.get("device/" + deviceId + "/data");
    }

    /**
     * 发布命令到设备
     */
    public void publishCommand(String deviceId, String command) throws MqttException {
        String topic = "device/" + deviceId + "/command";
        MqttMessage message = new MqttMessage(command.getBytes());
        message.setQos(1);
        mqttClient.publish(topic, message);
        log.info("[SCADAConnector] Command published: topic={}, command={}", topic, command);
    }

    /**
     * 获取统计信息
     */
    public Map<String, Object> getStats() {
        return Map.of(
                "messageCount", messageCount.get(),
                "errorCount", errorCount.get(),
                "latestDataCount", latestData.size(),
                "connected", mqttClient != null && mqttClient.isConnected()
        );
    }
}
