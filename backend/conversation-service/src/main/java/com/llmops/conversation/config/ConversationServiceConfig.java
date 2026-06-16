package com.llmops.conversation.config;

import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Configuration;

/**
 * 对话服务配置
 */
@Configuration
@EnableFeignClients(basePackages = "com.llmops.conversation.client")
public class ConversationServiceConfig {
}
