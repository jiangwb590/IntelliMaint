package com.llmops.knowledge.adapter.config;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * REST API适配器配置
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class RestApiAdapterConfig extends AdapterConfig {

    /**
     * API基础URL
     */
    private String baseUrl;

    /**
     * 认证类型: NONE, BASIC, BEARER, API_KEY, OAUTH2
     */
    private String authType;

    /**
     * 用户名（BASIC认证）
     */
    private String username;

    /**
     * 密码（BASIC认证）
     */
    private String password;

    /**
     * API密钥（API_KEY认证）
     */
    private String apiKey;

    /**
     * API密钥请求头名称
     */
    private String apiKeyHeader;

    /**
     * Bearer Token（BEARER认证）
     */
    private String bearerToken;

    /**
     * OAuth2 Token URL
     */
    private String oauthTokenUrl;

    /**
     * OAuth2 Client ID
     */
    private String oauthClientId;

    /**
     * OAuth2 Client Secret
     */
    private String oauthClientSecret;

    /**
     * 数据端点路径
     */
    private String dataEndpoint;

    /**
     * 请求方法: GET, POST
     */
    private String httpMethod;

    /**
     * 请求体模板（POST请求时使用）
     */
    private String requestBodyTemplate;

    /**
     * 响应数据路径（JSONPath表达式）
     */
    private String responseDataPath;

    /**
     * 数据映射规则（将外部数据映射到标准格式）
     */
    private String mappingRules;

    @Override
    public void validate() throws ConfigValidationException {
        if (baseUrl == null || baseUrl.isEmpty()) {
            throw new ConfigValidationException("baseUrl is required");
        }
        if (authType == null) {
            throw new ConfigValidationException("authType is required");
        }
    }
}
