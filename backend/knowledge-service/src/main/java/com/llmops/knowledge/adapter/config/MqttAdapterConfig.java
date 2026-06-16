package com.llmops.knowledge.adapter.config;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * MQTT适配器配置
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class MqttAdapterConfig extends AdapterConfig {

    /**
     * MQTT Broker地址
     */
    private String brokerUrl;

    /**
     * 客户端ID
     */
    private String clientId;

    /**
     * 用户名
     */
    private String username;

    /**
     * 密码
     */
    private String password;

    /**
     * 订阅主题列表（逗号分隔）
     */
    private String[] topics;

    /**
     * QoS级别: 0, 1, 2
     */
    private Integer qos;

    /**
     * 是否清除会话
     */
    private Boolean cleanSession;

    /**
     * 连接超时时间（秒）
     */
    private Integer connectionTimeout;

    /**
     * 心跳间隔（秒）
     */
    private Integer keepAliveInterval;

    /**
     * 是否启用SSL
     */
    private Boolean sslEnabled;

    /**
     * SSL证书路径
     */
    private String sslCertPath;

    /**
     * 消息格式: JSON, XML, CSV, CUSTOM
     */
    private String messageFormat;

    /**
     * 数据解析规则
     */
    private String parseRules;

    @Override
    public void validate() throws ConfigValidationException {
        if (brokerUrl == null || brokerUrl.isEmpty()) {
            throw new ConfigValidationException("brokerUrl is required");
        }
        if (topics == null || topics.length == 0) {
            throw new ConfigValidationException("topics is required");
        }
    }
}
