package com.llmops.knowledge.adapter.config;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * OPC-UA适配器配置
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class OpcUaAdapterConfig extends AdapterConfig {

    /**
     * OPC-UA服务器端点URL
     */
    private String endpointUrl;

    /**
     * 应用名称
     */
    private String applicationName;

    /**
     * 应用URI
     */
    private String applicationUri;

    /**
     * 安全策略: None, Basic128Rsa15, Basic256, Basic256Sha256
     */
    private String securityPolicy;

    /**
     * 安全模式: None, Sign, SignAndEncrypt
     */
    private String securityMode;

    /**
     * 用户名
     */
    private String username;

    /**
     * 密码
     */
    private String password;

    /**
     * 订阅的节点ID列表（逗号分隔）
     */
    private String[] nodeIds;

    /**
     * 发布间隔（毫秒）
     */
    private Integer publishingInterval;

    /**
     * 采样间隔（毫秒）
     */
    private Integer samplingInterval;

    /**
     * 队列大小
     */
    private Integer queueSize;

    /**
     * 是否使用安全证书
     */
    private Boolean useCertificate;

    /**
     * 证书路径
     */
    private String certificatePath;

    /**
     * 私钥路径
     */
    private String privateKeyPath;

    /**
     * 数据映射规则
     */
    private String mappingRules;

    @Override
    public void validate() throws ConfigValidationException {
        if (endpointUrl == null || endpointUrl.isEmpty()) {
            throw new ConfigValidationException("endpointUrl is required");
        }
        if (nodeIds == null || nodeIds.length == 0) {
            throw new ConfigValidationException("nodeIds is required");
        }
    }
}
