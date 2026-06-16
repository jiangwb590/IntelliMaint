package com.llmops.workflow.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * 工作流模板实体
 */
@Data
@Entity
@Table(name = "workflow_templates", indexes = {
    @Index(name = "idx_category", columnList = "category"),
    @Index(name = "idx_is_public", columnList = "is_public"),
    @Index(name = "idx_created_at", columnList = "created_at")
})
public class WorkflowTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /**
     * 模板名称
     */
    @Column(name = "name", nullable = false, length = 200)
    private String name;

    /**
     * 模板描述
     */
    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    /**
     * 模板图标
     */
    @Column(name = "icon", length = 500)
    private String icon;

    /**
     * 分类：productivity-效率工具, data-数据分析, ai-AI能力, integration-系统集成, custom-自定义
     */
    @Column(name = "category", length = 50)
    private String category;

    /**
     * 标签（JSON数组）
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "tags", columnDefinition = "json")
    private String[] tags;

    /**
     * 工作流定义（JSON）
     */
    @Column(name = "definition", columnDefinition = "TEXT")
    private String definition;

    /**
     * 节点数量
     */
    @Column(name = "node_count")
    private Integer nodeCount;

    /**
     * 是否公开
     */
    @Column(name = "is_public", nullable = false)
    private Boolean isPublic = true;

    /**
     * 创建者ID
     */
    @Column(name = "created_by")
    private UUID createdBy;

    /**
     * 创建者名称
     */
    @Column(name = "created_by_name", length = 100)
    private String createdByName;

    /**
     * 使用次数
     */
    @Column(name = "use_count")
    private Integer useCount = 0;

    /**
     * 点赞数
     */
    @Column(name = "like_count")
    private Integer likeCount = 0;

    /**
     * 排序权重
     */
    @Column(name = "sort_order")
    private Integer sortOrder = 0;

    /**
     * 状态：draft-草稿, published-已发布, archived-已归档
     */
    @Column(name = "status", length = 20)
    private String status = "published";

    /**
     * 匹配的故障类型，null 表示通用
     */
    @Column(name = "fault_type", length = 100)
    private String faultType;

    /**
     * 匹配的严重程度 HIGH/MEDIUM/LOW，null 表示不限
     */
    @Column(name = "severity", length = 20)
    private String severity;

    /**
     * 建案后是否自动触发
     */
    @Column(name = "auto_trigger", nullable = false)
    private Boolean autoTrigger = false;

    /**
     * 版本号（用于版本兼容，运行中实例保留原版本）
     */
    @Column(name = "version", nullable = false)
    private Integer version = 1;

    /**
     * 是否启用（软删除标志）
     */
    @Column(name = "enabled", nullable = false)
    private Boolean enabled = true;

    /**
     * 所属工作空间
     */
    @Column(name = "workspace_id")
    private UUID workspaceId;

    /**
     * 扩展元数据
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata", columnDefinition = "json")
    private Map<String, Object> metadata;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
