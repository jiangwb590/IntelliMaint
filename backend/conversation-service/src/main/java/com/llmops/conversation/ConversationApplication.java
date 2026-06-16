package com.llmops.conversation;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.context.annotation.ComponentScan;

/**
 * 对话服务启动类
 */
@SpringBootApplication
@ComponentScan(basePackages = {
        "com.llmops.conversation",
        "com.llmops.common.web.config",
        "com.llmops.common.web.exception"
})
@EnableDiscoveryClient
public class ConversationApplication {

    public static void main(String[] args) {
        SpringApplication.run(ConversationApplication.class, args);
    }
}
