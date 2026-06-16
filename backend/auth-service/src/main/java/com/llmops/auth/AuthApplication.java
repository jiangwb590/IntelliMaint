package com.llmops.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * 认证服务启动类
 */
@SpringBootApplication
@ComponentScan(basePackages = {"com.llmops.auth", "com.llmops.common"})
@EnableDiscoveryClient
@EnableJpaAuditing
@EnableAsync
@EntityScan(basePackages = {"com.llmops.auth.entity", "com.llmops.common.web.entity"})
@EnableJpaRepositories(basePackages = {"com.llmops.auth.repository", "com.llmops.common.web.repository"})
public class AuthApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthApplication.class, args);
    }
}
