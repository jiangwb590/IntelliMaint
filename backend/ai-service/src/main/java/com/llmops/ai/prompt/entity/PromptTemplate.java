package com.llmops.ai.prompt.entity;

import com.llmops.common.web.base.BaseEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Map;
import java.util.UUID;

/**
 * Prompt模板实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "prompt_templates", indexes = {
    @Index(name = "idx_workspace", columnList = "workspace_id"),
    @Index(name = "idx_app", columnList = "app_id"),
    @Index(name = "idx_key", columnList = "workspace_id, prompt_key"),
    @Index(name = "idx_status", columnList = "status")
})
public class PromptTemplate extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "app_id")
    private UUID appId;

    @Column(name = "prompt_key", nullable = false, length = 100)
    private String promptKey; // 唯一标识，如 "customer-service-greeting"

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "current_version", length = 20)
    private String currentVersion; // 当前使用的版本号

    @Column(name = "status", length = 20)
    private String status = "active"; // active, archived, deprecated

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "tags", columnDefinition = "jsonb")
    private Map<String, Object> tags;

    @Column(name = "category", length = 50)
    private String category; // system, user, few-shot, etc.
}
