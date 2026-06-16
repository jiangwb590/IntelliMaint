package com.llmops.knowledge.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 数据源适配器配置实体
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "sensor_adapter_config")
public class SensorAdapterConfigEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /**
     * 工作空间ID
     */
    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    /**
     * 适配器类型: REST_API, MQTT, OPC_UA, JDBC, CUSTOM
     */
    @Column(name = "adapter_type", nullable = false, length = 50)
    private String adapterType;

    /**
     * 配置名称
     */
    @Column(name = "name", nullable = false, length = 200)
    private String name;

    /**
     * 配置描述
     */
    @Column(name = "description", length = 500)
    private String description;

    /**
     * 配置详情（JSON格式）
     */
    @Column(name = "config_json", columnDefinition = "TEXT")
    private String configJson;

    /**
     * 是否启用
     */
    @Column(name = "enabled")
    private Boolean enabled;

    /**
     * 数据采集间隔（秒）
     */
    @Column(name = "poll_interval_seconds")
    private Integer pollIntervalSeconds;

    /**
     * 运行状态: STOPPED, RUNNING, ERROR
     */
    @Column(name = "status", length = 20)
    private String status;

    /**
     * 最后运行时间
     */
    @Column(name = "last_run_time")
    private LocalDateTime lastRunTime;

    /**
     * 最后错误信息
     */
    @Column(name = "last_error", length = 1000)
    private String lastError;

    /**
     * 创建人
     */
    @Column(name = "created_by")
    private String createdBy;

    /**
     * 创建时间
     */
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (enabled == null) {
            enabled = true;
        }
        if (status == null) {
            status = "STOPPED";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
