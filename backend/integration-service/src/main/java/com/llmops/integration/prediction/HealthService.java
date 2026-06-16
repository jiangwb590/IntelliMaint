package com.llmops.integration.prediction;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * 设备健康度服务
 * 
 * 提供健康度评估、查询、存储等功能
 */
@Slf4j
@Service
public class HealthService {

    private final HealthAssessmentEngine assessmentEngine;
    private final JdbcTemplate jdbcTemplate;
    
    @Autowired(required = false)
    private RedisTemplate<String, Object> redisTemplate;

    // 内存缓存（Redis 不可用时使用）
    private final Map<String, HealthAssessment> memoryCache = new ConcurrentHashMap<>();
    private final Map<String, List<HealthAssessment>> memoryHistory = new ConcurrentHashMap<>();

    private static final String HEALTH_CACHE_PREFIX = "health:assessment:";
    private static final String HEALTH_HISTORY_PREFIX = "health:history:";
    private static final long CACHE_TTL_HOURS = 1;

    public HealthService(HealthAssessmentEngine assessmentEngine, JdbcTemplate jdbcTemplate) {
        this.assessmentEngine = assessmentEngine;
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 评估设备健康度
     */
    public HealthAssessment assessHealth(UUID equipmentId) {
        // 获取设备指标
        EquipmentMetrics metrics = collectMetrics(equipmentId);
        
        // 获取规则配置
        HealthRuleConfig ruleConfig = getRuleConfig(metrics.getEquipmentType());
        
        // 执行评估
        HealthAssessment assessment = assessmentEngine.assess(equipmentId, metrics, ruleConfig);
        
        // 缓存结果
        cacheAssessment(assessment);
        
        // 存储历史记录
        saveAssessmentHistory(assessment);
        
        log.info("[HealthService] Health assessment completed: equipmentId={}, score={}, level={}",
                equipmentId, assessment.getHealthScore(), assessment.getHealthLevel());
        
        return assessment;
    }

    /**
     * 批量评估多个设备
     */
    public List<HealthAssessment> batchAssess(List<UUID> equipmentIds) {
        List<HealthAssessment> results = new ArrayList<>();
        for (UUID equipmentId : equipmentIds) {
            try {
                results.add(assessHealth(equipmentId));
            } catch (Exception e) {
                log.error("[HealthService] Failed to assess equipment {}: {}", equipmentId, e.getMessage());
            }
        }
        return results;
    }

    /**
     * 获取缓存的评估结果
     */
    public Optional<HealthAssessment> getCachedAssessment(UUID equipmentId) {
        String key = HEALTH_CACHE_PREFIX + equipmentId;
        
        // 优先使用 Redis
        if (redisTemplate != null) {
            try {
                Object cached = redisTemplate.opsForValue().get(key);
                if (cached instanceof HealthAssessment) {
                    return Optional.of((HealthAssessment) cached);
                }
            } catch (Exception e) {
                log.warn("[HealthService] Redis get failed, using memory cache: {}", e.getMessage());
            }
        }
        
        // 回退到内存缓存
        return Optional.ofNullable(memoryCache.get(key));
    }

    /**
     * 获取评估历史
     */
    public List<HealthAssessment> getAssessmentHistory(UUID equipmentId, int limit) {
        String key = HEALTH_HISTORY_PREFIX + equipmentId;
        List<HealthAssessment> result = new ArrayList<>();
        
        // 优先使用 Redis
        if (redisTemplate != null) {
            try {
                List<Object> history = redisTemplate.opsForList().range(key, 0, limit - 1);
                if (history != null) {
                    for (Object obj : history) {
                        if (obj instanceof HealthAssessment) {
                            result.add((HealthAssessment) obj);
                        }
                    }
                }
                return result;
            } catch (Exception e) {
                log.warn("[HealthService] Redis history get failed, using memory: {}", e.getMessage());
            }
        }
        
        // 回退到内存
        List<HealthAssessment> memoryList = memoryHistory.get(key);
        if (memoryList != null) {
            return memoryList.stream().limit(limit).toList();
        }
        return result;
    }

    /**
     * 收集设备指标
     */
    private EquipmentMetrics collectMetrics(UUID equipmentId) {
        // 尝试从实时数据缓存获取
        Map<String, Object> realtimeData = getRealtimeData(equipmentId);
        
        // 从数据库获取历史统计数据
        Map<String, Object> statsData = getStatsData(equipmentId);
        
        // 构建指标对象
        return EquipmentMetrics.builder()
                .equipmentId(equipmentId)
                .equipmentCode((String) realtimeData.getOrDefault("equipmentCode", ""))
                .equipmentName((String) realtimeData.getOrDefault("equipmentName", ""))
                .equipmentType((String) realtimeData.getOrDefault("equipmentType", ""))
                .faultCount30Days(getIntValue(statsData, "faultCount30Days", 0))
                .mtbf(getDoubleValue(statsData, "mtbf", 720.0))
                .mttr(getDoubleValue(statsData, "mttr", 2.0))
                .availability(getDoubleValue(statsData, "availability", 0.98))
                .performanceIndex(getDoubleValue(realtimeData, "performanceIndex", 0.9))
                .loadRate(getDoubleValue(realtimeData, "loadRate", 0.7))
                .maintenanceCompletionRate(getDoubleValue(statsData, "maintenanceCompletionRate", 0.95))
                .ageYears(getIntValue(statsData, "ageYears", 3))
                .environmentTemp(getDoubleValue(realtimeData, "temperature", 25.0))
                .vibrationLevel(getDoubleValue(realtimeData, "vibration", 1.5))
                .dataQuality(calculateDataQuality(realtimeData, statsData))
                .collectedAt(LocalDateTime.now())
                .build();
    }

    /**
     * 获取实时数据
     */
    private Map<String, Object> getRealtimeData(UUID equipmentId) {
        Map<String, Object> data = new HashMap<>();
        if (redisTemplate != null) {
            try {
                String key = "device:data:" + equipmentId;
                Map<Object, Object> entries = redisTemplate.opsForHash().entries(key);
                entries.forEach((k, v) -> data.put(String.valueOf(k), v));
            } catch (Exception e) {
                log.warn("[HealthService] Failed to get realtime data: {}", e.getMessage());
            }
        }
        return data;
    }

    /**
     * 获取统计数据
     */
    private Map<String, Object> getStatsData(UUID equipmentId) {
        Map<String, Object> data = new HashMap<>();
        try {
            // 查询设备基本信息和故障统计
            String sql = """
                SELECT 
                    e.equipment_code,
                    e.name as equipment_name,
                    e.model,
                    EXTRACT(YEAR FROM AGE(NOW(), e.purchase_date)) as age_years,
                    COUNT(fc.id) FILTER (WHERE fc.created_at > NOW() - INTERVAL '30 days') as fault_count_30d,
                    COALESCE(AVG(EXTRACT(EPOCH FROM (fc.updated_at - fc.created_at))/3600) 
                        FILTER (WHERE fc.status = 'CLOSED'), 0) as avg_mttr
                FROM equipment e
                LEFT JOIN fault_case fc ON fc.equipment_id = e.id
                WHERE e.id = ?
                GROUP BY e.id
                """;
            
            Map<String, Object> result = jdbcTemplate.queryForMap(sql, equipmentId);
            if (result != null) {
                data.putAll(result);
                
                // 转换字段名
                data.put("faultCount30Days", result.get("fault_count_30d"));
                data.put("ageYears", result.get("age_years"));
                data.put("mttr", result.get("avg_mttr"));
            }
        } catch (Exception e) {
            log.warn("[HealthService] Failed to get stats data: {}", e.getMessage());
        }
        return data;
    }

    /**
     * 获取规则配置
     */
    private HealthRuleConfig getRuleConfig(String equipmentType) {
        // TODO: 从数据库加载特定设备类型的规则配置
        // 目前返回默认配置
        return HealthRuleConfig.getDefault();
    }

    /**
     * 缓存评估结果
     */
    private void cacheAssessment(HealthAssessment assessment) {
        String key = HEALTH_CACHE_PREFIX + assessment.getEquipmentId();
        
        // 同时写入内存缓存
        memoryCache.put(key, assessment);
        
        // 尝试写入 Redis
        if (redisTemplate != null) {
            try {
                redisTemplate.opsForValue().set(key, assessment, CACHE_TTL_HOURS, TimeUnit.HOURS);
            } catch (Exception e) {
                log.warn("[HealthService] Redis cache failed, using memory only: {}", e.getMessage());
            }
        }
    }

    /**
     * 保存评估历史
     */
    private void saveAssessmentHistory(HealthAssessment assessment) {
        String key = HEALTH_HISTORY_PREFIX + assessment.getEquipmentId();
        
        // 同时写入内存
        memoryHistory.computeIfAbsent(key, k -> new ArrayList<>()).add(0, assessment);
        // 限制内存历史记录数量
        List<HealthAssessment> history = memoryHistory.get(key);
        if (history.size() > 100) {
            history.subList(100, history.size()).clear();
        }
        
        // 尝试写入 Redis
        if (redisTemplate != null) {
            try {
                redisTemplate.opsForList().leftPush(key, assessment);
                redisTemplate.opsForList().trim(key, 0, 99); // 保留最近100条
                redisTemplate.expire(key, 30, TimeUnit.DAYS);
            } catch (Exception e) {
                log.warn("[HealthService] Redis history save failed: {}", e.getMessage());
            }
        }
    }

    /**
     * 计算数据质量
     */
    private double calculateDataQuality(Map<String, Object> realtimeData, Map<String, Object> statsData) {
        int totalFields = 10;
        int availableFields = 0;
        
        if (realtimeData.containsKey("temperature")) availableFields++;
        if (realtimeData.containsKey("vibration")) availableFields++;
        if (realtimeData.containsKey("loadRate")) availableFields++;
        if (realtimeData.containsKey("performanceIndex")) availableFields++;
        
        if (statsData.containsKey("faultCount30Days")) availableFields++;
        if (statsData.containsKey("mttr")) availableFields++;
        if (statsData.containsKey("ageYears")) availableFields++;
        if (statsData.containsKey("equipment_name")) availableFields++;
        
        return (double) availableFields / totalFields;
    }

    private int getIntValue(Map<String, Object> map, String key, int defaultValue) {
        Object value = map.get(key);
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        return defaultValue;
    }

    private double getDoubleValue(Map<String, Object> map, String key, double defaultValue) {
        Object value = map.get(key);
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        return defaultValue;
    }

    /**
     * 定时评估所有关键设备（每小时执行）
     */
    @Scheduled(cron = "0 0 * * * ?")
    public void scheduledAssessment() {
        log.info("[HealthService] Starting scheduled health assessment...");
        
        // 获取关键设备列表
        List<UUID> criticalEquipment = getCriticalEquipmentList();
        
        int successCount = 0;
        for (UUID equipmentId : criticalEquipment) {
            try {
                assessHealth(equipmentId);
                successCount++;
            } catch (Exception e) {
                log.error("[HealthService] Scheduled assessment failed for {}: {}", equipmentId, e.getMessage());
            }
        }
        
        log.info("[HealthService] Scheduled assessment completed: {}/{} devices assessed", 
                successCount, criticalEquipment.size());
    }

    /**
     * 获取关键设备列表
     */
    private List<UUID> getCriticalEquipmentList() {
        try {
            String sql = "SELECT id FROM equipment WHERE status = 'normal' AND is_critical = true";
            return jdbcTemplate.queryForList(sql, UUID.class);
        } catch (Exception e) {
            log.warn("[HealthService] Failed to get critical equipment list: {}", e.getMessage());
            return Collections.emptyList();
        }
    }
}
