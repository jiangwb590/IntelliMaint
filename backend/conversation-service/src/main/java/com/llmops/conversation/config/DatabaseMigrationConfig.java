package com.llmops.conversation.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import jakarta.annotation.PostConstruct;

/**
 * 数据库迁移配置
 * 仅在约束仍存在时执行一次 DDL 变更，已变更则跳过
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class DatabaseMigrationConfig {

    private final JdbcTemplate jdbcTemplate;

    @PostConstruct
    public void migrate() {
        dropAppIdNotNullIfNeeded();
    }

    /**
     * 如果 conversations.app_id 仍有 NOT NULL 约束，则删除。
     * 检查 information_schema 判断约束是否已存在，避免重复执行 DDL。
     */
    private void dropAppIdNotNullIfNeeded() {
        try {
            String isNullable = jdbcTemplate.query(
                "SELECT is_nullable FROM information_schema.columns WHERE table_name = 'conversations' AND column_name = 'app_id'",
                (rs, rowNum) -> rs.getString("is_nullable"),
                (Object[]) null
            ).stream().findFirst().orElse(null);

            if ("NO".equals(isNullable)) {
                jdbcTemplate.execute("ALTER TABLE conversations ALTER COLUMN app_id DROP NOT NULL");
                log.info("已删除 conversations.app_id 的 NOT NULL 约束");
            } else {
                log.debug("conversations.app_id 已允许为空，跳过迁移");
            }
        } catch (Exception e) {
            log.warn("app_id NOT NULL 约束检查失败（表可能不存在）: {}", e.getMessage());
        }
    }
}
