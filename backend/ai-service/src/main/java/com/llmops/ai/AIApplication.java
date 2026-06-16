package com.llmops.ai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.context.annotation.ComponentScan;

/**
 * AI服务启动类
 */
@SpringBootApplication
@ComponentScan(basePackages = {
        "com.llmops.ai",
        "com.llmops.common.web.config",
        "com.llmops.common.web.exception"
})
@EnableDiscoveryClient
public class AIApplication {

    public static void main(String[] args) {
        SpringApplication.run(AIApplication.class, args);
    }
}
