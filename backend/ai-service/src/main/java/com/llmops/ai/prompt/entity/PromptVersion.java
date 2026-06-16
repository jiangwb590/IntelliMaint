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
 * Prompt版本实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "prompt_versions", indexes = {
    @Index(name = "idx_template", columnList = "template_id"),
    @Index(name = "idx_template_version", columnList = "template_id, version", unique = true),
    @Index(name = "idx_status", columnList = "status")
})
public class PromptVersion extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "template_id", nullable = false)
    private UUID templateId;

    @Column(name = "version", nullable = false, length = 20)
    private String version; // 版本号，如 "1.0.0"

    @Column(name = "content", columnDefinition = "TEXT", nullable = false)
    private String content; // Prompt内容

    @Column(name = "system_prompt", columnDefinition = "TEXT")
    private String systemPrompt; // 系统提示词

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "variables", columnDefinition = "jsonb")
    private Map<String, Object> variables; // 变量定义 {name, type, defaultValue, required}

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "few_shot_examples", columnDefinition = "jsonb")
    private Map<String, Object> fewShotExamples; // Few-shot示例

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "model_config", columnDefinition = "jsonb")
    private Map<String, Object> modelConfig; // 模型配置 {temperature, maxTokens, topP}

    @Column(name = "status", length = 20)
    private String status = "draft"; // draft, active, deprecated

    @Column(name = "is_default")
    private Boolean isDefault = false; // 是否为默认版本

    @Column(name = "traffic_percentage")
    private Integer trafficPercentage = 100; // A/B测试流量占比

    @Column(name = "change_log", columnDefinition = "TEXT")
    private String changeLog; // 版本变更说明

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metrics", columnDefinition = "jsonb")
    private Map<String, Object> metrics; // 效果指标 {usageCount, avgLatency, userRating}
}
