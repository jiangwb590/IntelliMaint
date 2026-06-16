package com.llmops.workflow.config;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * AI 配置类
 */
@Configuration
public class AIConfig {

    /**
     * 简单的 ChatModel 实现，用于测试
     * 实际项目中应该使用 DashScopeChatModel 或其他实现
     * 
     * 注意：此 Bean 已被注释，使用 Spring AI Alibaba 的自动配置
     * 如需启用 Mock 模式，请取消注释并添加 @Primary 注解
     */
    // @Bean
    // @Primary
    // public ChatModel chatModel() {
    //     return new SimpleChatModel();
    // }

    /**
     * 简单的 ChatModel 实现
     */
    public static class SimpleChatModel implements ChatModel {
        
        @Override
        public org.springframework.ai.chat.model.ChatResponse call(org.springframework.ai.chat.prompt.Prompt prompt) {
            // 简单实现，返回模拟响应
            String userMessage = prompt.getContents();
            String response = "这是一个模拟的AI响应。实际项目中应该调用真实的AI模型。\n\n您的输入：" + userMessage;
            
            var assistantMessage = new org.springframework.ai.chat.messages.AssistantMessage(response);
            var generation = new org.springframework.ai.chat.model.Generation(assistantMessage);
            
            return new org.springframework.ai.chat.model.ChatResponse(java.util.List.of(generation));
        }
        
        @Override
        public reactor.core.publisher.Flux<org.springframework.ai.chat.model.ChatResponse> stream(org.springframework.ai.chat.prompt.Prompt prompt) {
            return reactor.core.publisher.Flux.just(call(prompt));
        }
        
        @Override
        public org.springframework.ai.chat.prompt.ChatOptions getDefaultOptions() {
            return null;
        }
    }
}
