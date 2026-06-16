package com.llmops.knowledge.adapter.config;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * JDBC数据库适配器配置
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class JdbcAdapterConfig extends AdapterConfig {

    /**
     * 数据库驱动类名
     */
    private String driverClassName;

    /**
     * 数据库连接URL
     */
    private String jdbcUrl;

    /**
     * 用户名
     */
    private String username;

    /**
     * 密码
     */
    private String password;

    /**
     * 数据表名
     */
    private String tableName;

    /**
     * 查询SQL（自定义查询时使用）
     */
    private String querySql;

    /**
     * 设备ID字段名
     */
    private String equipmentIdField;

    /**
     * 设备编码字段名
     */
    private String equipmentCodeField;

    /**
     * 传感器类型字段名
     */
    private String sensorTypeField;

    /**
     * 数值字段名
     */
    private String valueField;

    /**
     * 时间戳字段名
     */
    private String timestampField;

    /**
     * 增量查询时间字段
     */
    private String incrementalField;

    /**
     * 增量查询起始时间
     */
    private String incrementalStartTime;

    /**
     * 字段映射规则
     */
    private String fieldMapping;

    @Override
    public void validate() throws ConfigValidationException {
        if (jdbcUrl == null || jdbcUrl.isEmpty()) {
            throw new ConfigValidationException("jdbcUrl is required");
        }
        if (tableName == null && querySql == null) {
            throw new ConfigValidationException("tableName or querySql is required");
        }
    }
}
