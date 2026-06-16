package com.llmops.workflow.entity;

import com.llmops.common.web.base.BaseEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 多智能体编排实体
 * 存储编排配置，可发布为应用
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "multi_agent_orchestration", indexes = {
    @Index(name = "idx_orchestration_workspace", columnList = "workspace_id"),
    @Index(name = "idx_orchestration_status", columnList = "status")
})
public class MultiAgentOrchestration extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    /**
     * 编排模式：sequential, parallel, routing, loop
     */
    @Column(name = "mode", nullable = false, length = 20)
    private String mode = "sequential";

    /**
     * Agent 配置列表（JSON）
     */
    @Column(name = "agents", columnDefinition = "JSON")
    @JdbcTypeCode(SqlTypes.JSON)
    private List<AgentConfig> agents;

    /**
     * 循环执行配置（JSON）
     */
    @Column(name = "loop_config", columnDefinition = "JSON")
    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> loopConfig;

    /**
     * 系统提示词模板（可选）
     */
    @Column(name = "system_prompt", columnDefinition = "TEXT")
    private String systemPrompt;

    /**
     * 欢迎消息
     */
    @Column(name = "welcome_message", columnDefinition = "TEXT")
    private String welcomeMessage;

    /**
     * 关联的应用ID（发布后）
     */
    @Column(name = "app_id")
    private UUID appId;

    /**
     * 发布令牌（供外部调用）
     */
    @Column(name = "publish_token", length = 50)
    private String publishToken;

    /**
     * 状态：draft, published, archived
     */
    @Column(name = "status", length = 20)
    private String status = "draft";

    /**
     * 创建者ID
     */
    @Column(name = "created_by", length = 100)
    private String createdBy;

    /**
     * 发布时间
     */
    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    /**
     * 元数据（扩展字段）
     */
    @Column(name = "metadata", columnDefinition = "JSON")
    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> metadata;

    /**
     * Agent 配置
     */
    @Data
    public static class AgentConfig {
        private String name;
        private String instruction;
        private List<String> tools;
        private Map<String, Object> metadata;
    }
}
