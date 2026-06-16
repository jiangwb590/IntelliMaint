package com.llmops.knowledge.adapter.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.knowledge.adapter.AbstractSensorDataAdapter;
import com.llmops.knowledge.adapter.AdapterException;
import com.llmops.knowledge.adapter.AdapterHealthStatus;
import com.llmops.knowledge.adapter.config.JdbcAdapterConfig;
import com.llmops.knowledge.dto.SensorDataDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import javax.sql.DataSource;
import java.sql.Driver;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * JDBC数据库适配器实现
 * 通过JDBC从外部数据库轮询获取传感器数据
 * 
 * 支持功能:
 * - 多种数据库(MySQL/PostgreSQL/Oracle/SQL Server等)
 * - 增量查询
 * - 自定义SQL
 * - 字段映射
 * - 批量读取
 * - 连接池
 */
@Slf4j
public class JdbcAdapter extends AbstractSensorDataAdapter<JdbcAdapterConfig> {

    public static final String TYPE = "JDBC";

    private final ThreadPoolTaskScheduler scheduler;
    private DataSource dataSource;
    private JdbcTemplate jdbcTemplate;
    private ScheduledFuture<?> scheduledTask;
    private String lastIncrementalValue;
    private final AtomicInteger consecutiveErrors = new AtomicInteger(0);
    private volatile LocalDateTime lastPullTime;

    public JdbcAdapter(ThreadPoolTaskScheduler scheduler) {
        this.scheduler = scheduler;
    }

    @Override
    public String getType() {
        return TYPE;
    }

    @Override
    public String getName() {
        return "JDBC数据库适配器";
    }

    @Override
    public String getDescription() {
        return "通过JDBC从外部数据库（如SCADA、MES历史数据库）轮询传感器数据";
    }

    @Override
    protected void doStart() throws Exception {
        // 初始化数据源
        initDataSource();

        // 初始化增量查询起点
        if (config.getIncrementalStartTime() != null) {
            lastIncrementalValue = config.getIncrementalStartTime();
        }

        // 启动定时任务
        int intervalSeconds = config.getPollIntervalSeconds() != null ? 
                config.getPollIntervalSeconds() : 60;
        
        scheduledTask = scheduler.scheduleAtFixedRate(() -> {
            try {
                pullAndProcess();
                consecutiveErrors.set(0);
            } catch (Exception e) {
                int errors = consecutiveErrors.incrementAndGet();
                log.error("Failed to pull data from JDBC (errors: {}): {}", errors, e.getMessage());
                
                int maxErrors = config.getRetryCount() != null ? config.getRetryCount() : 5;
                if (errors >= maxErrors) {
                    log.error("Too many consecutive errors, stopping adapter: {}", config.getConfigId());
                    stop();
                }
            }
        }, Duration.ofSeconds(intervalSeconds));

        log.info("JDBC adapter started: id={}, interval={}s, url={}", 
                config.getConfigId(), intervalSeconds, config.getJdbcUrl());
    }

    @Override
    protected void doStop() {
        if (scheduledTask != null) {
            scheduledTask.cancel(false);
            scheduledTask = null;
        }
        
        // 关闭数据源连接池
        if (dataSource instanceof AutoCloseable) {
            try {
                ((AutoCloseable) dataSource).close();
            } catch (Exception e) {
                log.warn("Error closing datasource: {}", e.getMessage());
            }
        }
        
        dataSource = null;
        jdbcTemplate = null;
        
        log.info("JDBC adapter stopped: id={}", config.getConfigId());
    }

    @Override
    public List<SensorDataDTO> pull() throws AdapterException {
        try {
            return doPull();
        } catch (Exception e) {
            throw new AdapterException(config.getConfigId(), TYPE, "Pull failed", e);
        }
    }

    /**
     * 初始化数据源
     */
    private void initDataSource() throws Exception {
        try {
            // 加载驱动类
            Class<?> driverClass = Class.forName(config.getDriverClassName());
            Driver driver = (Driver) driverClass.getDeclaredConstructor().newInstance();

            // 创建数据源
            SimpleDriverDataSource ds = new SimpleDriverDataSource();
            ds.setDriver(driver);
            ds.setUrl(config.getJdbcUrl());
            ds.setUsername(config.getUsername());
            ds.setPassword(config.getPassword());

            this.dataSource = ds;
            this.jdbcTemplate = new JdbcTemplate(ds);

            // 测试连接
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            log.info("JDBC datasource initialized successfully");

        } catch (ClassNotFoundException e) {
            throw new AdapterException(config.getConfigId(), TYPE, 
                    "JDBC driver not found: " + config.getDriverClassName(), e);
        } catch (Exception e) {
            throw new AdapterException(config.getConfigId(), TYPE, 
                    "Failed to initialize datasource: " + e.getMessage(), e);
        }
    }

    /**
     * 拉取并处理数据
     */
    private void pullAndProcess() throws AdapterException {
        List<SensorDataDTO> dataList = pull();
        
        if (dataList != null && !dataList.isEmpty()) {
            UUID workspaceId = UUID.fromString(config.getWorkspaceId());
            processData(workspaceId, dataList);
        }
        
        lastPullTime = LocalDateTime.now();
    }

    /**
     * 执行数据拉取
     */
    private List<SensorDataDTO> doPull() {
        String sql = buildQuerySql();
        log.debug("Executing SQL: {}", sql);

        List<Map<String, Object>> rows;
        try {
            rows = jdbcTemplate.queryForList(sql);
        } catch (Exception e) {
            throw new RuntimeException("SQL execution failed: " + e.getMessage(), e);
        }

        List<SensorDataDTO> result = new ArrayList<>();
        String incrementalField = config.getIncrementalField();

        for (Map<String, Object> row : rows) {
            try {
                SensorDataDTO dto = mapToSensorData(row);
                if (dto != null && dto.getSensorType() != null && dto.getValue() != null) {
                    result.add(dto);

                    // 更新增量值
                    if (incrementalField != null && row.containsKey(incrementalField)) {
                        Object value = row.get(incrementalField);
                        if (value != null) {
                            lastIncrementalValue = String.valueOf(value);
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("Failed to map row to SensorData: {}", e.getMessage());
            }
        }

        log.debug("Pulled {} records from database", result.size());
        return result;
    }

    /**
     * 构建查询SQL
     */
    private String buildQuerySql() {
        // 使用自定义SQL
        if (config.getQuerySql() != null && !config.getQuerySql().isEmpty()) {
            String sql = config.getQuerySql();
            
            // 替换增量参数
            if (lastIncrementalValue != null) {
                sql = sql.replace("${lastValue}", quoteValue(lastIncrementalValue));
                sql = sql.replace("{{lastValue}}", quoteValue(lastIncrementalValue));
                sql = sql.replace(":lastValue", quoteValue(lastIncrementalValue));
            }
            
            // 替换时间参数
            sql = sql.replace("${currentTime}", quoteValue(LocalDateTime.now().toString()));
            sql = sql.replace("${oneHourAgo}", quoteValue(LocalDateTime.now().minusHours(1).toString()));
            
            return sql;
        }

        // 构建默认查询
        StringBuilder sql = new StringBuilder("SELECT ");
        
        // 选择字段
        List<String> fields = new ArrayList<>();
        if (config.getEquipmentIdField() != null) fields.add(config.getEquipmentIdField() + " AS equipment_id");
        if (config.getEquipmentCodeField() != null) fields.add(config.getEquipmentCodeField() + " AS equipment_code");
        if (config.getSensorTypeField() != null) fields.add(config.getSensorTypeField() + " AS sensor_type");
        if (config.getValueField() != null) fields.add(config.getValueField() + " AS value");
        if (config.getTimestampField() != null) fields.add(config.getTimestampField() + " AS timestamp");
        
        // 增量字段
        if (config.getIncrementalField() != null) {
            fields.add(config.getIncrementalField() + " AS incremental_id");
        }
        
        if (fields.isEmpty()) {
            sql.append("*");
        } else {
            sql.append(String.join(", ", fields));
        }
        
        sql.append(" FROM ").append(config.getTableName());

        // 增量查询条件
        if (config.getIncrementalField() != null && lastIncrementalValue != null) {
            sql.append(" WHERE ").append(config.getIncrementalField())
               .append(" > ").append(quoteValue(lastIncrementalValue));
        }

        // 排序
        if (config.getIncrementalField() != null) {
            sql.append(" ORDER BY ").append(config.getIncrementalField()).append(" ASC");
        }

        // 限制条数
        sql.append(" LIMIT 1000");

        return sql.toString();
    }

    /**
     * 值加引号
     */
    private String quoteValue(String value) {
        if (value == null) return "NULL";
        return "'" + value.replace("'", "''") + "'";
    }

    /**
     * 映射数据库行到SensorDataDTO
     */
    private SensorDataDTO mapToSensorData(Map<String, Object> row) {
        SensorDataDTO dto = new SensorDataDTO();

        // 使用字段映射
        if (config.getFieldMapping() != null && !config.getFieldMapping().isEmpty()) {
            applyFieldMapping(dto, row);
        } else {
            applyDefaultMapping(dto, row);
        }

        // 设置数据来源
        dto.setDataSource("JDBC");

        // 默认时间戳
        if (dto.getTimestamp() == null) {
            dto.setTimestamp(LocalDateTime.now());
        }

        return dto;
    }

    /**
     * 应用字段映射规则
     * 格式: sourceField1=targetField1,sourceField2=targetField2
     */
    private void applyFieldMapping(SensorDataDTO dto, Map<String, Object> row) {
        try {
            String[] mappings = config.getFieldMapping().split(",");
            for (String mapping : mappings) {
                String[] parts = mapping.split("=");
                if (parts.length == 2) {
                    String sourceField = parts[0].trim();
                    String targetField = parts[1].trim();
                    Object value = getValueFromRow(row, sourceField);
                    if (value != null) {
                        setFieldValue(dto, targetField, value);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to apply field mapping: {}", e.getMessage());
            applyDefaultMapping(dto, row);
        }
    }

    /**
     * 应用默认映射
     */
    private void applyDefaultMapping(SensorDataDTO dto, Map<String, Object> row) {
        // 设备信息
        dto.setEquipmentId(getStringValue(row, "equipment_id", "equipmentId", "device_id"));
        dto.setEquipmentCode(getStringValue(row, "equipment_code", "equipmentCode", "device_code", "device"));
        
        // 传感器信息
        dto.setSensorCode(getStringValue(row, "sensor_code", "sensorCode", "sensor_id"));
        dto.setSensorName(getStringValue(row, "sensor_name", "sensorName", "name"));
        dto.setSensorType(getStringValue(row, "sensor_type", "sensorType", "type"));
        
        // 数值
        dto.setValue(getDoubleValue(row, "value", "val", "reading", "data_value"));
        dto.setUnit(getStringValue(row, "unit", "uom", "units"));
        
        // 阈值
        dto.setThresholdMin(getDoubleValue(row, "threshold_min", "min_value", "lower_limit"));
        dto.setThresholdMax(getDoubleValue(row, "threshold_max", "max_value", "upper_limit"));
        
        // 时间
        dto.setTimestamp(getDateTimeValue(row, "timestamp", "time", "record_time", "created_at"));
    }

    /**
     * 从行中获取值（支持多种列名格式）
     */
    private Object getValueFromRow(Map<String, Object> row, String... fieldNames) {
        for (String name : fieldNames) {
            // 尝试原始名称
            if (row.containsKey(name)) {
                return row.get(name);
            }
            // 尝试小写
            String lowerName = name.toLowerCase();
            if (row.containsKey(lowerName)) {
                return row.get(lowerName);
            }
            // 尝试下划线转驼峰
            String camelName = toCamelCase(name);
            if (row.containsKey(camelName)) {
                return row.get(camelName);
            }
        }
        return null;
    }

    private String getStringValue(Map<String, Object> row, String... fieldNames) {
        Object value = getValueFromRow(row, fieldNames);
        return value != null ? String.valueOf(value) : null;
    }

    private Double getDoubleValue(Map<String, Object> row, String... fieldNames) {
        Object value = getValueFromRow(row, fieldNames);
        if (value == null) return null;
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        try {
            return Double.parseDouble(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private LocalDateTime getDateTimeValue(Map<String, Object> row, String... fieldNames) {
        Object value = getValueFromRow(row, fieldNames);
        if (value == null) return null;
        
        if (value instanceof java.sql.Timestamp) {
            return ((java.sql.Timestamp) value).toLocalDateTime();
        }
        if (value instanceof LocalDateTime) {
            return (LocalDateTime) value;
        }
        if (value instanceof java.util.Date) {
            return ((java.util.Date) value).toInstant()
                    .atZone(java.time.ZoneId.systemDefault())
                    .toLocalDateTime();
        }
        
        // 尝试解析字符串
        String strValue = value.toString();
        try {
            if (strValue.contains("T")) {
                return LocalDateTime.parse(strValue.replace("Z", ""));
            }
            if (strValue.matches("\\d+")) {
                long timestamp = Long.parseLong(strValue);
                if (timestamp > 1e12) {
                    return LocalDateTime.ofEpochSecond(timestamp / 1000, 0, java.time.ZoneOffset.UTC);
                } else {
                    return LocalDateTime.ofEpochSecond(timestamp, 0, java.time.ZoneOffset.UTC);
                }
            }
        } catch (Exception ignored) {
        }
        
        return null;
    }

    /**
     * 设置字段值
     */
    private void setFieldValue(SensorDataDTO dto, String field, Object value) {
        switch (field.toLowerCase()) {
            case "equipmentid" -> dto.setEquipmentId(value != null ? value.toString() : null);
            case "equipmentcode" -> dto.setEquipmentCode(value != null ? value.toString() : null);
            case "sensorcode" -> dto.setSensorCode(value != null ? value.toString() : null);
            case "sensorname" -> dto.setSensorName(value != null ? value.toString() : null);
            case "sensortype" -> dto.setSensorType(value != null ? value.toString() : null);
            case "value" -> {
                if (value instanceof Number) {
                    dto.setValue(((Number) value).doubleValue());
                } else if (value != null) {
                    dto.setValue(Double.parseDouble(value.toString()));
                }
            }
            case "unit" -> dto.setUnit(value != null ? value.toString() : null);
            case "timestamp" -> {
                if (value instanceof LocalDateTime) {
                    dto.setTimestamp((LocalDateTime) value);
                } else if (value instanceof java.sql.Timestamp) {
                    dto.setTimestamp(((java.sql.Timestamp) value).toLocalDateTime());
                }
            }
        }
    }

    /**
     * 下划线转驼峰
     */
    private String toCamelCase(String str) {
        if (str == null || !str.contains("_")) return str;
        StringBuilder result = new StringBuilder();
        boolean nextUpper = false;
        for (char c : str.toCharArray()) {
            if (c == '_') {
                nextUpper = true;
            } else {
                result.append(nextUpper ? Character.toUpperCase(c) : c);
                nextUpper = false;
            }
        }
        return result.toString();
    }

    @Override
    protected AdapterHealthStatus doHealthCheck() {
        if (jdbcTemplate == null) {
            return AdapterHealthStatus.unhealthy("JDBC datasource not initialized");
        }

        try {
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            return AdapterHealthStatus.builder()
                    .status(AdapterHealthStatus.Status.UP)
                    .connected(true)
                    .lastSuccessTime(lastPullTime)
                    .details("Database connection healthy")
                    .build();
        } catch (Exception e) {
            return AdapterHealthStatus.unhealthy("Database connection failed: " + e.getMessage());
        }
    }
}