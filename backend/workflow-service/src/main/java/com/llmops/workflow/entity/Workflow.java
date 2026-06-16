package com.llmops.workflow.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 工作流实体
 */
@Data
@Entity
@Table(name = "workflows")
@EntityListeners(AuditingEntityListener.class)
public class Workflow {

    /**
     * 工作流ID
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /**
     * 所属工作空间ID
     */
    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    /**
     * 工作流名称
     */
    @Column(name = "name", nullable = false, length = 100)
    private String name;

    /**
     * 英文名称（用于API调用）
     */
    @Column(name = "name_en", nullable = false, length = 100)
    private String nameEn;

    /**
     * 工作流描述
     */
    @Column(name = "description", length = 1000)
    private String description;

    /**
     * 图标URL
     */
    @Column(name = "icon_url", length = 500)
    private String iconUrl;

    /**
     * 工作流定义（JSON格式，包含节点和连接信息）
     */
    @Lob
    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(name = "definition", columnDefinition = "text")
    private String definition;

    /**
     * 状态：draft-草稿，published-已发布，disabled-已禁用
     */
    @Column(name = "status", length = 20)
    private String status = "draft";

    /**
     * 节点数量
     */
    @Column(name = "node_count")
    private Integer nodeCount = 0;

    /**
     * 创建时间
     */
    @CreatedDate
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /**
     * 创建者ID
     */
    @Column(name = "created_by")
    private UUID createdBy;

    /**
     * 更新者ID
     */
    @Column(name = "updated_by")
    private UUID updatedBy;
}