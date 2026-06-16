package com.llmops.common.web.health;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;

/**
 * 自定义健康检查指示器
 * 检查数据库和 Redis 连接状态
 */
@Slf4j
@Component
public class CustomHealthIndicator implements HealthIndicator {

    private final DataSource dataSource;
    
    @Autowired(required = false)
    private RedisConnectionFactory redisConnectionFactory;

    public CustomHealthIndicator(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public Health health() {
        Health.Builder builder = Health.up();
        
        // 检查数据库
        checkDatabase(builder);
        
        // 检查 Redis（仅当配置了 Redis 时）
        if (redisConnectionFactory != null) {
            checkRedis(builder);
        }
        
        return builder.build();
    }

    /**
     * 检查数据库连接
     */
    private void checkDatabase(Health.Builder builder) {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metaData = connection.getMetaData();
            builder.withDetail("database.product", metaData.getDatabaseProductName());
            builder.withDetail("database.version", metaData.getDatabaseProductVersion());
            builder.withDetail("database.url", connection.getMetaData().getURL());
            log.debug("Database health check passed: {}", metaData.getDatabaseProductName());
        } catch (Exception e) {
            log.error("Database health check failed", e);
            builder.withDetail("database.error", e.getMessage()).down();
        }
    }

    /**
     * 检查 Redis 连接
     */
    private void checkRedis(Health.Builder builder) {
        try {
            String pong = redisConnectionFactory.getConnection().ping();
            builder.withDetail("redis.status", pong);
            log.debug("Redis health check passed: {}", pong);
        } catch (Exception e) {
            log.error("Redis health check failed", e);
            builder.withDetail("redis.error", e.getMessage()).down();
        }
    }
}