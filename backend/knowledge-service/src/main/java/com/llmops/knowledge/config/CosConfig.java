package com.llmops.knowledge.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 腾讯云 COS 配置
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "cos")
public class CosConfig {

    /**
     * Secret ID
     */
    private String secretId;

    /**
     * Secret Key
     */
    private String secretKey;

    /**
     * 地域
     */
    private String region;

    /**
     * 协议
     */
    private String scheme = "https";

    /**
     * 存储桶名称
     */
    private String bucket;

    /**
     * 上传路径前缀
     */
    private String pathPrefix = "documents/";
}
