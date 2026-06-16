package com.llmops.knowledge;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * 知识库服务启动类
 */
@SpringBootApplication(exclude = {org.apache.rocketmq.spring.autoconfigure.RocketMQAutoConfiguration.class})
@ComponentScan(basePackages = {
        "com.llmops.knowledge",
        "com.llmops.common.web.config",
        "com.llmops.common.web.exception"
})
@EnableDiscoveryClient
@EnableFeignClients
@EnableJpaAuditing
@EnableScheduling
@EnableConfigurationProperties
public class KnowledgeApplication {

    public static void main(String[] args) {
        SpringApplication.run(KnowledgeApplication.class, args);
    }
}
