package com.llmops.integration.connector;

import com.llmops.integration.dto.SyncResult;

import java.util.Map;

/**
 * 系统连接器接口
 * 所有外部系统适配器都需要实现此接口
 */
public interface Connector {

    /**
     * 获取连接器类型
     * @return 连接器类型标识 (MES, ERP, SCADA, CMMS, NOTIFY)
     */
    ConnectorType getType();

    /**
     * 获取连接器名称
     * @return 连接器显示名称
     */
    String getName();

    /**
     * 初始化连接器
     * @param config 连接配置
     * @return 是否初始化成功
     */
    boolean initialize(Map<String, Object> config);

    /**
     * 测试连接
     * @return 连接是否正常
     */
    boolean testConnection();

    /**
     * 执行数据同步
     * @param syncType 同步类型 (FULL, INCREMENTAL)
     * @return 同步结果
     */
    SyncResult sync(SyncType syncType);

    /**
     * 关闭连接器，释放资源
     */
    void shutdown();

    /**
     * 获取连接器状态
     * @return 连接器状态
     */
    ConnectorStatus getStatus();

    /**
     * 连接器类型枚举
     */
    enum ConnectorType {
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
     * 同步类型枚举
     */
    enum SyncType {
        FULL("全量同步"),
        INCREMENTAL("增量同步");

        private final String description;

        SyncType(String description) {
            this.description = description;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 连接器状态枚举
     */
    enum ConnectorStatus {
        UNINITIALIZED("未初始化"),
        INITIALIZING("初始化中"),
        READY("就绪"),
        CONNECTING("连接中"),
        SYNCING("同步中"),
        ERROR("异常"),
        SHUTDOWN("已关闭");

        private final String description;

        ConnectorStatus(String description) {
            this.description = description;
        }

        public String getDescription() {
            return description;
        }
    }
}
