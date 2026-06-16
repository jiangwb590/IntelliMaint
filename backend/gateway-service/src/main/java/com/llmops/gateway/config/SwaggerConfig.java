package com.llmops.gateway.config;

import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger API文档聚合配置
 */
@Configuration
public class SwaggerConfig {

    /**
     * Auth Service API
     */
    @Bean
    public GroupedOpenApi authServiceApi() {
        return GroupedOpenApi.builder()
                .group("auth-service")
                .displayName("认证服务")
                .pathsToMatch("/api/v1/auth/**", "/api/v1/users/**", "/api/v1/workspaces/**")
                .build();
    }

    /**
     * App Service API
     */
    @Bean
    public GroupedOpenApi appServiceApi() {
        return GroupedOpenApi.builder()
                .group("app-service")
                .displayName("应用服务")
                .pathsToMatch("/api/v1/apps/**", "/api/v1/templates/**")
                .build();
    }

    /**
     * Workflow Service API
     */
    @Bean
    public GroupedOpenApi workflowServiceApi() {
        return GroupedOpenApi.builder()
                .group("workflow-service")
                .displayName("工作流服务")
                .pathsToMatch("/api/v1/workflows/**", "/api/v1/executions/**")
                .build();
    }

    /**
     * Conversation Service API
     */
    @Bean
    public GroupedOpenApi conversationServiceApi() {
        return GroupedOpenApi.builder()
                .group("conversation-service")
                .displayName("对话服务")
                .pathsToMatch("/api/v1/conversations/**", "/api/v1/messages/**")
                .build();
    }

    /**
     * Knowledge Service API
     */
    @Bean
    public GroupedOpenApi knowledgeServiceApi() {
        return GroupedOpenApi.builder()
                .group("knowledge-service")
                .displayName("知识库服务")
                .pathsToMatch("/api/v1/knowledge-bases/**", "/api/v1/documents/**")
                .build();
    }

    /**
     * Plugin Service API
     */
    @Bean
    public GroupedOpenApi pluginServiceApi() {
        return GroupedOpenApi.builder()
                .group("plugin-service")
                .displayName("插件服务")
                .pathsToMatch("/api/v1/plugins/**", "/api/v1/tools/**")
                .build();
    }
}
