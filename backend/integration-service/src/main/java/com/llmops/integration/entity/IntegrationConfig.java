package com.llmops.integration.entity;

import com.llmops.common.web.base.BaseEntity;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * 集成配置实体
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "integration_config", schema = "llmops_integration")
public class IntegrationConfig extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /**
     * 工作空间ID
     */
    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    /**
     * 连接器名称
     */
    @Column(name = "name", nullable = false, length = 100)
    private String name;

    /**
     * 连接器类型
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "connector_type", nullable = false)
    private ConnectorType connectorType;

    /**
     * 连接器配置（JSON）
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "config", columnDefinition = "jsonb")
    private Map<String, Object> config;

    /**
     * 状态
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    @Builder.Default
    private ConnectorStatus status = ConnectorStatus.INACTIVE;

    /**
     * 同步间隔（秒）
     */
    @Column(name = "sync_interval_seconds")
    @Builder.Default
    private Integer syncIntervalSeconds = 3600;

    /**
     * 最后同步时间
     */
    @Column(name = "last_sync_at")
    private LocalDateTime lastSyncAt;

    /**
     * 最后同步记录数
     */
    @Column(name = "last_sync_count")
    private Integer lastSyncCount;

    /**
     * 错误消息
     */
    @Column(name = "error_message", length = 500)
    private String errorMessage;

    /**
     * 是否启用
     */
    @Column(name = "enabled")
    @Builder.Default
    private Boolean enabled = true;

    /**
     * 描述
     */
    @Column(name = "description", length = 500)
    private String description;

    /**
     * 连接器类型枚举
     */
    public enum ConnectorType {
        MES("MES系统"),
        ERP("ERP系统"),
        SCADA("SCADA/PLC"),
        CMMS("CMMS维修系统"),
        NOTIFY("通知平台"),
        CUSTOM("自定义");

        private final String description;

        ConnectorType(String description) {
            this.description = description;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 连接器状态枚举
     */
    public enum ConnectorStatus {
        INACTIVE("未激活"),
        ACTIVE("已激活"),
        ERROR("异常"),
        SYNCING("同步中");

        private final String description;

        ConnectorStatus(String description) {
            this.description = description;
        }

        public String getDescription() {
            return description;
        }
    }
}
