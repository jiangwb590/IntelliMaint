package com.llmops.integration.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * 设备数据服务
 * 处理设备实时数据的存储、查询和告警
 */
@Slf4j
@Service
public class DeviceDataService {

    private final JdbcTemplate jdbcTemplate;
    
    @Autowired(required = false)
    private RedisTemplate<String, Object> redisTemplate;

    // 内存缓存（Redis 不可用时使用）
    private final Map<String, Map<String, Object>> memoryDataCache = new ConcurrentHashMap<>();
    private final Map<String, Map<String, Object>> memoryAlertCache = new ConcurrentHashMap<>();

    private static final String DEVICE_DATA_PREFIX = "device:data:";
    private static final String DEVICE_ALERT_PREFIX = "device:alert:";
    private static final long DATA_TTL_HOURS = 24;

    public DeviceDataService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 存储设备数据点
     */
    public void storeDataPoint(UUID deviceId, String metricName, Object value, Long timestamp) {
        String key = DEVICE_DATA_PREFIX + deviceId + ":" + metricName;
        long ts = timestamp != null ? timestamp : System.currentTimeMillis();
        
        Map<String, Object> dataPoint = new HashMap<>();
        dataPoint.put("deviceId", deviceId.toString());
        dataPoint.put("metric", metricName);
        dataPoint.put("value", value);
        dataPoint.put("timestamp", ts);
        dataPoint.put("createdAt", LocalDateTime.now().toString());
        
        // 存储到内存
        memoryDataCache.put(key, dataPoint);
        
        // 尝试存储到 Redis（实时数据）
        if (redisTemplate != null) {
            try {
                redisTemplate.opsForHash().putAll(key, dataPoint);
                redisTemplate.expire(key, DATA_TTL_HOURS, TimeUnit.HOURS);
            } catch (Exception e) {
                log.warn("[DeviceDataService] Redis store failed: {}", e.getMessage());
            }
        }
        
        log.debug("[DeviceDataService] Stored data point: device={}, metric={}, value={}", 
                deviceId, metricName, value);
    }

    /**
     * 批量存储设备数据
     */
    public void storeDataPoints(List<DeviceDataPoint> dataPoints) {
        for (DeviceDataPoint dp : dataPoints) {
            storeDataPoint(dp.getDeviceId(), dp.getMetricName(), dp.getValue(), dp.getTimestamp());
        }
    }

    /**
     * 获取设备最新数据
     */
    public Map<String, Object> getLatestData(UUID deviceId) {
        String prefix = DEVICE_DATA_PREFIX + deviceId + ":";
        Map<String, Object> result = new HashMap<>();
        
        // 从内存获取
        memoryDataCache.forEach((key, value) -> {
            if (key.startsWith(prefix)) {
                String metricName = (String) value.get("metric");
                if (metricName != null) {
                    result.put(metricName, value);
                }
            }
        });
        
        // 尝试从 Redis 获取
        if (redisTemplate != null) {
            try {
                String pattern = DEVICE_DATA_PREFIX + deviceId + ":*";
                redisTemplate.keys(pattern).forEach(key -> {
                    Map<Object, Object> entries = redisTemplate.opsForHash().entries(key);
                    if (!entries.isEmpty()) {
                        String metricName = entries.get("metric") != null ? entries.get("metric").toString() : null;
                        if (metricName != null) {
                            result.put(metricName, entries);
                        }
                    }
                });
            } catch (Exception e) {
                log.warn("[DeviceDataService] Redis get failed: {}", e.getMessage());
            }
        }
        
        return result;
    }

    /**
     * 获取设备指定指标的最近数据
     */
    public Object getLatestMetric(UUID deviceId, String metricName) {
        String key = DEVICE_DATA_PREFIX + deviceId + ":" + metricName;
        
        // 从内存获取
        Map<String, Object> data = memoryDataCache.get(key);
        if (data != null) {
            return data.get("value");
        }
        
        // 尝试从 Redis 获取
        if (redisTemplate != null) {
            try {
                return redisTemplate.opsForHash().get(key, "value");
            } catch (Exception e) {
                log.warn("[DeviceDataService] Redis get metric failed: {}", e.getMessage());
            }
        }
        
        return null;
    }

    /**
     * 检查告警条件
     */
    public void checkAlert(UUID deviceId, String metricName, Object value, AlertRule rule) {
        if (!(value instanceof Number)) {
            return;
        }
        
        double numValue = ((Number) value).doubleValue();
        boolean shouldAlert = false;
        String alertLevel = "INFO";
        
        if (rule.getCriticalThreshold() != null && numValue >= rule.getCriticalThreshold()) {
            shouldAlert = true;
            alertLevel = "CRITICAL";
        } else if (rule.getWarningThreshold() != null && numValue >= rule.getWarningThreshold()) {
            shouldAlert = true;
            alertLevel = "WARNING";
        }
        
        if (shouldAlert) {
            triggerAlert(deviceId, metricName, numValue, alertLevel, rule);
        }
    }

    /**
     * 触发告警
     */
    private void triggerAlert(UUID deviceId, String metricName, double value, 
                              String alertLevel, AlertRule rule) {
        String alertId = UUID.randomUUID().toString();
        String key = DEVICE_ALERT_PREFIX + alertId;
        
        Map<String, Object> alert = new HashMap<>();
        alert.put("id", alertId);
        alert.put("deviceId", deviceId.toString());
        alert.put("metric", metricName);
        alert.put("value", value);
        alert.put("level", alertLevel);
        alert.put("ruleName", rule.getName());
        alert.put("message", String.format("设备 %s 的 %s 值 %.2f 触发 %s 告警", 
                deviceId, metricName, value, alertLevel));
        alert.put("timestamp", System.currentTimeMillis());
        alert.put("acknowledged", false);
        
        // 存储到内存
        memoryAlertCache.put(key, alert);
        
        // 尝试存储到 Redis
        if (redisTemplate != null) {
            try {
                redisTemplate.opsForHash().putAll(key, alert);
            } catch (Exception e) {
                log.warn("[DeviceDataService] Redis alert store failed: {}", e.getMessage());
            }
        }
        
        log.warn("[DeviceDataService] Alert triggered: device={}, metric={}, value={}, level={}", 
                deviceId, metricName, value, alertLevel);
        
        // TODO: 通过 NotifyConnector 发送通知
        // TODO: 触发故障诊断工作流
    }

    /**
     * 获取设备活跃告警
     */
    public List<Map<String, Object>> getActiveAlerts(UUID deviceId) {
        List<Map<String, Object>> alerts = new java.util.ArrayList<>();
        
        // 从内存获取
        memoryAlertCache.forEach((key, alert) -> {
            if (deviceId.toString().equals(alert.get("deviceId"))) {
                if (!Boolean.TRUE.equals(alert.get("acknowledged"))) {
                    alerts.add(new HashMap<>(alert));
                }
            }
        });
        
        // 尝试从 Redis 获取
        if (redisTemplate != null) {
            try {
                String pattern = DEVICE_ALERT_PREFIX + "*";
                redisTemplate.keys(pattern).forEach(key -> {
                    Map<Object, Object> entries = redisTemplate.opsForHash().entries(key);
                    if (!entries.isEmpty() && deviceId.toString().equals(entries.get("deviceId"))) {
                        if (!Boolean.TRUE.equals(entries.get("acknowledged"))) {
                            Map<String, Object> alert = new java.util.HashMap<>();
                            entries.forEach((k, v) -> alert.put(String.valueOf(k), v));
                            alerts.add(alert);
                        }
                    }
                });
            } catch (Exception e) {
                log.warn("[DeviceDataService] Redis get alerts failed: {}", e.getMessage());
            }
        }
        
        return alerts;
    }

    /**
     * 确认告警
     */
    public void acknowledgeAlert(String alertId) {
        String key = DEVICE_ALERT_PREFIX + alertId;
        
        // 更新内存
        Map<String, Object> alert = memoryAlertCache.get(key);
        if (alert != null) {
            alert.put("acknowledged", true);
            alert.put("acknowledgedAt", LocalDateTime.now().toString());
        }
        
        // 尝试更新 Redis
        if (redisTemplate != null) {
            try {
                redisTemplate.opsForHash().put(key, "acknowledged", true);
                redisTemplate.opsForHash().put(key, "acknowledgedAt", LocalDateTime.now().toString());
            } catch (Exception e) {
                log.warn("[DeviceDataService] Redis acknowledge failed: {}", e.getMessage());
            }
        }
        
        log.info("[DeviceDataService] Alert acknowledged: id={}", alertId);
    }

    /**
     * 持久化数据到数据库（定时任务）
     */
    @Scheduled(fixedRate = 60000) // 每分钟执行一次
    public void persistDataToDatabase() {
        // 将 Redis 中的数据批量写入 PostgreSQL 时序表
        // 实际实现需要根据时序数据库方案调整
        log.debug("[DeviceDataService] Persisting data to database...");
    }

    // ================== 内部类 ==================

    /**
     * 设备数据点
     */
    @lombok.Data
    @lombok.AllArgsConstructor
    @lombok.NoArgsConstructor
    public static class DeviceDataPoint {
        private UUID deviceId;
        private String metricName;
        private Object value;
        private Long timestamp;
        private Map<String, Object> metadata;
    }

    /**
     * 告警规则
     */
    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class AlertRule {
        private String name;
        private String metricName;
        private Double warningThreshold;
        private Double criticalThreshold;
        private String comparison; // GT, LT, EQ
        private Integer durationSeconds;
    }
}
