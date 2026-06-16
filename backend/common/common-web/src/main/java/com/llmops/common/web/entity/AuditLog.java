package com.llmops.common.web.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 审计日志实体
 */
@Data
@Entity
@Table(name = "audit_log", indexes = {
    @Index(name = "idx_audit_user", columnList = "user_id"),
    @Index(name = "idx_audit_workspace", columnList = "workspace_id"),
    @Index(name = "idx_audit_action", columnList = "action"),
    @Index(name = "idx_audit_resource", columnList = "resource_type, resource_id"),
    @Index(name = "idx_audit_time", columnList = "created_at")
})
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /**
     * 工作空间ID
     */
    @Column(name = "workspace_id")
    private UUID workspaceId;

    /**
     * 操作用户ID
     */
    @Column(name = "user_id", nullable = false)
    private String userId;

    /**
     * 用户名
     */
    @Column(name = "user_name")
    private String userName;

    /**
     * 操作类型：CREATE, UPDATE, DELETE, READ, EXECUTE, LOGIN, LOGOUT, etc.
     */
    @Column(name = "action", nullable = false, length = 50)
    private String action;

    /**
     * 资源类型：WORKFLOW, APP, KNOWLEDGE_BASE, PLUGIN, etc.
     */
    @Column(name = "resource_type", length = 50)
    private String resourceType;

    /**
     * 资源ID
     */
    @Column(name = "resource_id")
    private UUID resourceId;

    /**
     * 资源名称
     */
    @Column(name = "resource_name", length = 255)
    private String resourceName;

    /**
     * 操作详情（JSON格式）
     */
    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    /**
     * 操作前数据（JSON格式）
     */
    @Column(name = "old_value", columnDefinition = "TEXT")
    private String oldValue;

    /**
     * 操作后数据（JSON格式）
     */
    @Column(name = "new_value", columnDefinition = "TEXT")
    private String newValue;

    /**
     * 操作结果：SUCCESS, FAILURE
     */
    @Column(name = "result", length = 20)
    private String result = "SUCCESS";

    /**
     * 错误信息
     */
    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    /**
     * 客户端IP
     */
    @Column(name = "client_ip", length = 50)
    private String clientIp;

    /**
     * 用户代理
     */
    @Column(name = "user_agent", length = 500)
    private String userAgent;

    /**
     * 请求路径
     */
    @Column(name = "request_path", length = 500)
    private String requestPath;

    /**
     * 请求方法
     */
    @Column(name = "request_method", length = 10)
    private String requestMethod;

    /**
     * 执行时长（毫秒）
     */
    @Column(name = "duration_ms")
    private Long durationMs;

    /**
     * 创建时间
     */
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
