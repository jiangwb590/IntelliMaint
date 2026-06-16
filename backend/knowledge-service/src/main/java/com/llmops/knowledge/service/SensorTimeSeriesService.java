package com.llmops.knowledge.service;

import com.llmops.knowledge.dto.SensorAggregateDTO;
import com.llmops.knowledge.dto.SensorAggregateDTO.*;
import com.llmops.knowledge.entity.SensorData;
import com.llmops.knowledge.repository.SensorDataRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 传感器时序数据查询服务
 * 提供高效的历史数据查询和聚合分析功能
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SensorTimeSeriesService {

    private final JdbcTemplate jdbcTemplate;
    private final SensorDataRepository sensorDataRepository;

    /**
     * 查询传感器趋势数据（用于图表展示）
     * 自动选择最优查询策略：原始数据或聚合数据
     */
    public List<SensorTrend> getSensorTrends(
            UUID equipmentId,
            LocalDateTime startTime,
            LocalDateTime endTime,
            AggregateInterval interval,
            List<String> sensorTypes) {

        // 根据时间范围选择查询策略
        long hours = java.time.Duration.between(startTime, endTime).toHours();
        boolean useAggregate = hours > 24; // 超过24小时使用聚合数据

        List<SensorTrend> trends = new ArrayList<>();

        if (useAggregate) {
            // 查询聚合视图
            trends = queryAggregateTrends(equipmentId, startTime, endTime, interval, sensorTypes);
        } else {
            // 查询原始数据
            trends = queryRawTrends(equipmentId, startTime, endTime, sensorTypes);
        }

        return trends;
    }

    /**
     * 查询原始数据趋势
     */
    private List<SensorTrend> queryRawTrends(
            UUID equipmentId,
            LocalDateTime startTime,
            LocalDateTime endTime,
            List<String> sensorTypes) {

        String sql = """
            SELECT sensor_type, sensor_name, unit, timestamp, value, is_abnormal
            FROM sensor_data
            WHERE equipment_id = ?
              AND timestamp >= ?
              AND timestamp <= ?
            """;

        if (sensorTypes != null && !sensorTypes.isEmpty()) {
            sql += " AND sensor_type IN (" + sensorTypes.stream()
                    .map(t -> "?")
                    .collect(Collectors.joining(",")) + ")";
        }

        sql += " ORDER BY sensor_type, timestamp";

        List<Object> params = new ArrayList<>();
        params.add(equipmentId);
        params.add(startTime);
        params.add(endTime);
        if (sensorTypes != null && !sensorTypes.isEmpty()) {
            params.addAll(sensorTypes);
        }

        // 按传感器类型分组
        Map<String, List<DataPoint>> groupedData = new LinkedHashMap<>();

        jdbcTemplate.query(sql, params.toArray(), (rs) -> {
            String sensorType = rs.getString("sensor_type");
            DataPoint point = DataPoint.builder()
                    .timestamp(rs.getTimestamp("timestamp").toLocalDateTime())
                    .value(rs.getDouble("value"))
                    .isAbnormal(rs.getBoolean("is_abnormal"))
                    .build();

            groupedData.computeIfAbsent(sensorType, k -> new ArrayList<>()).add(point);
        });

        // 构建趋势结果
        return groupedData.entrySet().stream().map(entry -> {
            String sensorType = entry.getKey();
            List<DataPoint> points = entry.getValue();

            // 计算统计信息
            DoubleSummaryStatistics stats = points.stream()
                    .mapToDouble(DataPoint::getValue)
                    .summaryStatistics();

            long abnormalCount = points.stream()
                    .filter(p -> Boolean.TRUE.equals(p.getIsAbnormal()))
                    .count();

            return SensorTrend.builder()
                    .sensorType(sensorType)
                    .dataPoints(points)
                    .statistics(Statistics.builder()
                            .avg(stats.getAverage())
                            .min(stats.getMin())
                            .max(stats.getMax())
                            .count((long) points.size())
                            .abnormalCount(abnormalCount)
                            .build())
                    .build();
        }).collect(Collectors.toList());
    }

    /**
     * 查询聚合数据趋势
     */
    private List<SensorTrend> queryAggregateTrends(
            UUID equipmentId,
            LocalDateTime startTime,
            LocalDateTime endTime,
            AggregateInterval interval,
            List<String> sensorTypes) {

        // 根据间隔选择聚合视图
        String viewName = switch (interval) {
            case MINUTE_1, MINUTE_5, MINUTE_15 -> "sensor_data_1min";
            case HOUR_1, HOUR_6 -> "sensor_data_1hour";
            case DAY_1 -> "sensor_data_1day";
        };

        String bucketInterval = interval.getPostgresInterval();

        String sql = String.format("""
            SELECT 
                sensor_type,
                time_bucket('%s', bucket) AS bucket,
                AVG(avg_value) AS avg_value,
                MIN(min_value) AS min_value,
                MAX(max_value) AS max_value,
                AVG(std_value) AS std_value,
                SUM(sample_count) AS sample_count,
                SUM(abnormal_count) AS abnormal_count
            FROM %s
            WHERE equipment_id = ?
              AND bucket >= ?
              AND bucket <= ?
            """, bucketInterval, viewName);

        if (sensorTypes != null && !sensorTypes.isEmpty()) {
            sql += " AND sensor_type IN (" + sensorTypes.stream()
                    .map(t -> "?")
                    .collect(Collectors.joining(",")) + ")";
        }

        sql += " GROUP BY sensor_type, time_bucket('%s', bucket) ORDER BY sensor_type, bucket".formatted(bucketInterval);

        List<Object> params = new ArrayList<>();
        params.add(equipmentId);
        params.add(startTime);
        params.add(endTime);
        if (sensorTypes != null && !sensorTypes.isEmpty()) {
            params.addAll(sensorTypes);
        }

        // 按传感器类型分组
        Map<String, List<DataPoint>> groupedData = new LinkedHashMap<>();
        Map<String, Statistics.StatisticsBuilder> statsBuilders = new HashMap<>();

        jdbcTemplate.query(sql, params.toArray(), (rs) -> {
            String sensorType = rs.getString("sensor_type");
            LocalDateTime bucket = rs.getTimestamp("bucket").toLocalDateTime();
            Double avgValue = rs.getDouble("avg_value");

            DataPoint point = DataPoint.builder()
                    .timestamp(bucket)
                    .value(avgValue)
                    .build();

            groupedData.computeIfAbsent(sensorType, k -> new ArrayList<>()).add(point);

            // 更新统计信息
            Statistics.StatisticsBuilder statsBuilder = statsBuilders.computeIfAbsent(
                    sensorType, k -> Statistics.builder());
            // 聚合查询的统计信息需要额外计算

        });

        // 构建趋势结果
        return groupedData.entrySet().stream().map(entry -> {
            String sensorType = entry.getKey();
            List<DataPoint> points = entry.getValue();

            DoubleSummaryStatistics stats = points.stream()
                    .mapToDouble(DataPoint::getValue)
                    .summaryStatistics();

            return SensorTrend.builder()
                    .sensorType(sensorType)
                    .dataPoints(points)
                    .statistics(Statistics.builder()
                            .avg(stats.getAverage())
                            .min(stats.getMin())
                            .max(stats.getMax())
                            .count((long) points.size())
                            .build())
                    .build();
        }).collect(Collectors.toList());
    }

    /**
     * 获取设备传感器统计概览
     */
    public Map<String, Object> getSensorStatistics(UUID equipmentId, LocalDateTime startTime, LocalDateTime endTime) {
        String sql = """
            SELECT 
                sensor_type,
                COUNT(*) AS total_samples,
                COUNT(*) FILTER (WHERE is_abnormal) AS abnormal_samples,
                AVG(value) AS avg_value,
                MIN(value) AS min_value,
                MAX(value) AS max_value,
                STDDEV(value) AS std_value
            FROM sensor_data
            WHERE equipment_id = ?
              AND timestamp >= ?
              AND timestamp <= ?
            GROUP BY sensor_type
            """;

        List<Map<String, Object>> sensorStats = jdbcTemplate.query(sql,
                ps -> {
                    ps.setObject(1, equipmentId);
                    ps.setTimestamp(2, java.sql.Timestamp.valueOf(startTime));
                    ps.setTimestamp(3, java.sql.Timestamp.valueOf(endTime));
                },
                (rs, rowNum) -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("sensorType", rs.getString("sensor_type"));
                    map.put("totalSamples", rs.getLong("total_samples"));
                    map.put("abnormalSamples", rs.getLong("abnormal_samples"));
                    map.put("avgValue", rs.getDouble("avg_value"));
                    map.put("minValue", rs.getDouble("min_value"));
                    map.put("maxValue", rs.getDouble("max_value"));
                    map.put("stdValue", rs.getDouble("std_value"));
                    map.put("healthScore", calculateHealthScore(
                            rs.getLong("abnormal_samples"),
                            rs.getLong("total_samples")));
                    return map;
                });

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("equipmentId", equipmentId.toString());
        result.put("startTime", startTime.toString());
        result.put("endTime", endTime.toString());
        result.put("sensors", sensorStats);

        // 计算总体健康评分
        double overallHealth = sensorStats.stream()
                .mapToDouble(s -> (Double) s.get("healthScore"))
                .average()
                .orElse(100.0);

        result.put("overallHealthScore", Math.round(overallHealth));

        return result;
    }

    /**
     * 获取工作空间异常数据概览
     */
    public List<Map<String, Object>> getAbnormalOverview(UUID workspaceId, int hours) {
        String sql = """
            SELECT 
                e.id AS equipment_id,
                e.name AS equipment_name,
                sd.sensor_type,
                sd.sensor_name,
                sd.value,
                sd.unit,
                sd.threshold_min,
                sd.threshold_max,
                sd.timestamp,
                EXTRACT(EPOCH FROM (NOW() - sd.timestamp)) / 60 AS minutes_ago
            FROM sensor_data sd
            JOIN equipment e ON e.id = sd.equipment_id
            WHERE e.workspace_id = ?
              AND sd.is_abnormal = TRUE
              AND sd.timestamp >= NOW() - INTERVAL '%d hours'
            ORDER BY sd.timestamp DESC
            LIMIT 100
            """.formatted(hours);

        return jdbcTemplate.query(sql,
                ps -> ps.setObject(1, workspaceId),
                (rs, rowNum) -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("equipmentId", rs.getObject("equipment_id", UUID.class).toString());
                    map.put("equipmentName", rs.getString("equipment_name"));
                    map.put("sensorType", rs.getString("sensor_type"));
                    map.put("sensorName", rs.getString("sensor_name"));
                    map.put("value", rs.getDouble("value"));
                    map.put("unit", rs.getString("unit"));
                    map.put("thresholdMin", rs.getDouble("threshold_min"));
                    map.put("thresholdMax", rs.getDouble("threshold_max"));
                    map.put("timestamp", rs.getTimestamp("timestamp").toLocalDateTime().toString());
                    map.put("minutesAgo", Math.round(rs.getDouble("minutes_ago")));
                    return map;
                });
    }

    /**
     * 获取设备健康趋势（按天）
     */
    public List<Map<String, Object>> getHealthTrend(UUID equipmentId, int days) {
        String sql = """
            SELECT 
                bucket,
                sensor_types,
                total_samples,
                abnormal_samples,
                health_score
            FROM v_equipment_health_trend
            WHERE equipment_id = ?
              AND bucket >= NOW() - INTERVAL '%d days'
            ORDER BY bucket ASC
            """.formatted(days);

        return jdbcTemplate.query(sql,
                ps -> ps.setObject(1, equipmentId),
                (rs, rowNum) -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("date", rs.getTimestamp("bucket").toLocalDateTime().toLocalDate().toString());
                    map.put("sensorTypes", rs.getInt("sensor_types"));
                    map.put("totalSamples", rs.getLong("total_samples"));
                    map.put("abnormalSamples", rs.getLong("abnormal_samples"));
                    map.put("healthScore", rs.getDouble("health_score"));
                    return map;
                });
    }

    /**
     * 数据降采样
     * 对指定时间范围内的数据进行降采样，减少数据点数量
     */
    public List<DataPoint> downsample(
            UUID equipmentId,
            String sensorType,
            LocalDateTime startTime,
            LocalDateTime endTime,
            int targetPoints) {

        // 计算时间间隔
        long totalMinutes = java.time.Duration.between(startTime, endTime).toMinutes();
        long bucketMinutes = Math.max(1, totalMinutes / targetPoints);

        String sql = """
            SELECT 
                time_bucket('%d minutes', timestamp) AS bucket,
                AVG(value) AS avg_value,
                MIN(value) AS min_value,
                MAX(value) AS max_value,
                COUNT(*) FILTER (WHERE is_abnormal) > 0 AS has_abnormal
            FROM sensor_data
            WHERE equipment_id = ?
              AND sensor_type = ?
              AND timestamp >= ?
              AND timestamp <= ?
            GROUP BY time_bucket('%d minutes', timestamp)
            ORDER BY bucket
            """.formatted(bucketMinutes, bucketMinutes);

        return jdbcTemplate.query(sql,
                ps -> {
                    ps.setObject(1, equipmentId);
                    ps.setString(2, sensorType);
                    ps.setTimestamp(3, java.sql.Timestamp.valueOf(startTime));
                    ps.setTimestamp(4, java.sql.Timestamp.valueOf(endTime));
                },
                (rs, rowNum) -> DataPoint.builder()
                        .timestamp(rs.getTimestamp("bucket").toLocalDateTime())
                        .value(rs.getDouble("avg_value"))
                        .isAbnormal(rs.getBoolean("has_abnormal"))
                        .build());
    }

    /**
     * 计算健康评分
     */
    private double calculateHealthScore(long abnormalSamples, long totalSamples) {
        if (totalSamples == 0) return 100.0;
        double abnormalRate = (double) abnormalSamples / totalSamples;
        return Math.max(0, 100 - abnormalRate * 100);
    }
}
