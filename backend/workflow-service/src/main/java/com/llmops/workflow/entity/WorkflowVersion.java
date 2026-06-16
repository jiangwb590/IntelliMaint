package com.llmops.workflow.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 工作流版本实体
 */
@Data
@Entity
@Table(name = "workflow_versions", indexes = {
    @Index(name = "idx_workflow_id", columnList = "workflow_id"),
    @Index(name = "idx_version_number", columnList = "workflow_id,version_number")
})
@EntityListeners(AuditingEntityListener.class)
public class WorkflowVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /**
     * 关联的工作流ID
     */
    @Column(name = "workflow_id", nullable = false)
    private UUID workflowId;

    /**
     * 版本号（从1开始递增）
     */
    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    /**
     * 版本描述
     */
    @Column(name = "description", length = 500)
    private String description;

    /**
     * 工作流定义（JSON格式）
     */
    @Column(name = "definition", columnDefinition = "TEXT")
    private String definition;

    /**
     * 发布人ID
     */
    @Column(name = "published_by")
    private UUID publishedBy;

    /**
     * 发布人名称
     */
    @Column(name = "published_by_name", length = 100)
    private String publishedByName;

    /**
     * 是否是当前版本
     */
    @Column(name = "is_current", nullable = false)
    private Boolean isCurrent = false;

    /**
     * 状态：draft-草稿, published-已发布, archived-已归档
     */
    @Column(name = "status", length = 20, nullable = false)
    private String status = "draft";

    /**
     * 创建时间
     */
    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    /**
     * 节点数量
     */
    @Column(name = "node_count")
    private Integer nodeCount;

    /**
     * 备注信息
     */
    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;
}