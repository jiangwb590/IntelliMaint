package com.llmops.common.web.ratelimit;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

/**
 * 速率限制配置
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "rate-limit")
public class RateLimitProperties {

    /**
     * 是否启用限流
     */
    private boolean enabled = true;

    /**
     * 默认窗口大小（秒）
     */
    private int defaultWindow = 60;

    /**
     * 默认最大请求数
     */
    private int defaultMaxRequests = 100;

    /**
     * 自定义限流规则
     * key: 规则名称
     * value: 限流配置
     */
    private Map<String, RateLimitRule> rules = new HashMap<>();

    @Data
    public static class RateLimitRule {
        /**
         * 时间窗口（秒）
         */
        private int window;

        /**
         * 最大请求数
         */
        private int maxRequests;

        /**
         * 限流类型
         */
        private String type = "IP";
    }
}
