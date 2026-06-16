package com.llmops.workflow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * 工作流服务启动类
 */
@SpringBootApplication
@ComponentScan(basePackages = {
        "com.llmops.workflow",
        "com.llmops.common.web.config",
        "com.llmops.common.web.exception"
})
@EnableDiscoveryClient
@EnableFeignClients
@EnableAsync
@EnableJpaAuditing
@EntityScan(basePackages = {"com.llmops.workflow.entity", "com.llmops.common.web.entity"})
@EnableJpaRepositories(basePackages = {"com.llmops.workflow.repository", "com.llmops.common.web.repository"})
public class WorkflowApplication {

    public static void main(String[] args) {
        SpringApplication.run(WorkflowApplication.class, args);
    }
}
