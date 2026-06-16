package com.llmops.gateway.config;

import com.llmops.gateway.filter.JwtAuthFilter;
import com.llmops.gateway.filter.LogFilter;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;

/**
 * 网关配置
 */
@Configuration
public class GatewayConfig {

    @Bean
    @Order(-1)
    public GlobalFilter logFilter() {
        return new LogFilter();
    }

    // JwtAuthFilter 已通过 @Component + @RequiredArgsConstructor 自动注册，
    // 不需要在此手动创建 Bean
}
