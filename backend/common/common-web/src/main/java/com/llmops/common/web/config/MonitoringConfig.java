package com.llmops.common.web.config;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tag;
import io.micrometer.core.instrument.Tags;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.autoconfigure.metrics.MeterRegistryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.UUID;

/**
 * 监控配置
 * 配置 Prometheus 指标收集
 */
@Configuration
public class MonitoringConfig {

    @Value("${spring.application.name:unknown}")
    private String applicationName;

    @Value("${server.port:8080}")
    private String serverPort;

    @Value("${llmops.instance.id:}")
    private String instanceId;

    /**
     * 自定义 MeterRegistry，添加通用标签
     */
    @Bean
    public MeterRegistryCustomizer<MeterRegistry> metricsCommonTags() {
        return registry -> {
            String hostname = getHostname();
            String instance = instanceId.isEmpty() ? 
                    hostname + ":" + serverPort : instanceId;
            
            registry.config().commonTags(
                    Tags.of(
                            Tag.of("application", applicationName),
                            Tag.of("instance", instance),
                            Tag.of("host", hostname),
                            Tag.of("port", serverPort)
                    )
            );
        };
    }

    /**
     * 获取主机名
     */
    private String getHostname() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException e) {
            return "unknown";
        }
    }
}
