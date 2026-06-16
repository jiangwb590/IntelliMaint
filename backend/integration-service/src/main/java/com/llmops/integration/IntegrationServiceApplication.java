package com.llmops.integration;

import com.llmops.integration.service.ConnectorManager;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 系统集成服务启动类
 */
@SpringBootApplication
@ComponentScan(
    basePackages = {
        "com.llmops.integration",
        "com.llmops.common.web.config",
        "com.llmops.common.web.exception",
        "com.llmops.common.web.interceptor",
        "com.llmops.common.web.auth",
        "com.llmops.common.web.health",
        "com.llmops.common.core"
    }
)
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.llmops")
@EnableScheduling
public class IntegrationServiceApplication {

    public static void main(String[] args) {
        ConfigurableApplicationContext context = SpringApplication.run(IntegrationServiceApplication.class, args);
        
        // 启动后加载所有活跃的连接器
        ConnectorManager connectorManager = context.getBean(ConnectorManager.class);
        connectorManager.loadActiveConnectors();
    }
}
