package com.llmops.integration.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 数据源解析器 — 根据模板的dataSource配置从对应服务查询数据
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataSourceResolver {

    private final JdbcTemplate jdbcTemplate;

    /**
     * 解析数据源并获取报表数据
     */
    public List<Map<String, Object>> resolve(String dataSource, Map<String, Object> parameters) {
        try {
            return switch (dataSource) {
                case "MAINTENANCE_WORKORDER" -> queryWorkOrders(parameters);
                case "INSPECTION_RECORD" -> queryInspectionRecords(parameters);
                case "FAULT_CASE" -> queryFaultCases(parameters);
                case "EQUIPMENT_STATUS" -> queryEquipmentStatus(parameters);
                case "COMPLIANCE_AUDIT" -> queryComplianceAudits(parameters);
                case "PERFORMANCE_KPI" -> queryPerformanceKpi(parameters);
                default -> {
                    log.warn("Unknown data source: {}, returning empty list", dataSource);
                    yield Collections.emptyList();
                }
            };
        } catch (Exception e) {
            log.error("Failed to resolve data source {}: {}", dataSource, e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<Map<String, Object>> queryWorkOrders(Map<String, Object> params) {
        String sql = """
            SELECT wo.id, wo.order_number, wo.description, wo.status, wo.priority, wo.type,
                   wo.equipment_id, wo.assigned_technician_name, wo.equipment_name,
                   wo.created_at, wo.completed_at
            FROM work_order wo
            WHERE 1=1
            """;
        List<Object> args = new ArrayList<>();
        sql = appendDateFilter(sql, params, args, "wo");
        sql = appendWorkspaceFilter(sql, params, args, "wo");
        sql += " ORDER BY wo.created_at DESC";
        return jdbcTemplate.queryForList(sql, args.toArray());
    }

    private List<Map<String, Object>> queryInspectionRecords(Map<String, Object> params) {
        String sql = """
            SELECT ir.id, ir.route_id, ir.route_name, ir.inspector_name, ir.status,
                   ir.total_checkpoints, ir.completed_checkpoints, ir.abnormal_count,
                   ir.started_at, ir.completed_at, ir.created_at
            FROM inspection_record ir
            WHERE 1=1
            """;
        List<Object> args = new ArrayList<>();
        sql = appendDateFilter(sql, params, args, "ir");
        sql = appendWorkspaceFilter(sql, params, args, "ir");
        sql += " ORDER BY ir.created_at DESC";
        return jdbcTemplate.queryForList(sql, args.toArray());
    }

    private List<Map<String, Object>> queryFaultCases(Map<String, Object> params) {
        String sql = """
            SELECT fc.id, fc.title, fc.status, fc.risk_level, fc.equipment_id,
                   fc.description, fc.created_at, fc.updated_at
            FROM fault_case fc
            WHERE 1=1
            """;
        List<Object> args = new ArrayList<>();
        sql = appendDateFilter(sql, params, args, "fc");
        sql = appendWorkspaceFilter(sql, params, args, "fc");
        sql += " ORDER BY fc.created_at DESC";
        return jdbcTemplate.queryForList(sql, args.toArray());
    }

    private List<Map<String, Object>> queryEquipmentStatus(Map<String, Object> params) {
        String sql = """
            SELECT e.id, e.name, e.code, e.status, e.location,
                   e.health_score, e.last_maintenance_date, e.install_date
            FROM equipment e
            WHERE 1=1
            """;
        List<Object> args = new ArrayList<>();
        if (params.get("workspaceId") != null) {
            sql += " AND e.workspace_id = ?";
            args.add(params.get("workspaceId"));
        }
        sql += " ORDER BY e.name ASC";
        return jdbcTemplate.queryForList(sql, args.toArray());
    }

    private List<Map<String, Object>> queryComplianceAudits(Map<String, Object> params) {
        String sql = """
            SELECT ca.id, ca.audit_name, ca.status, ca.overall_score,
                   ca.auditor_name, ca.audit_date, ca.created_at
            FROM compliance_audit ca
            WHERE 1=1
            """;
        List<Object> args = new ArrayList<>();
        sql = appendDateFilter(sql, params, args, "ca");
        sql = appendWorkspaceFilter(sql, params, args, "ca");
        sql += " ORDER BY ca.created_at DESC";
        return jdbcTemplate.queryForList(sql, args.toArray());
    }

    private List<Map<String, Object>> queryPerformanceKpi(Map<String, Object> params) {
        String sql = """
            SELECT eo.id, eo.equipment_id, eo.date, eo.shift,
                   eo.availability_rate, eo.performance_rate, eo.quality_rate, eo.oee_rate,
                   eo.planned_production_time, eo.unplanned_downtime, eo.actual_run_time,
                   e.name as equipment_name, e.code as equipment_code
            FROM equipment_oee eo
            LEFT JOIN equipment e ON eo.equipment_id = e.id
            WHERE 1=1
            """;
        List<Object> args = new ArrayList<>();
        if (params.get("workspaceId") != null) {
            sql += " AND eo.workspace_id = ?";
            args.add(params.get("workspaceId"));
        }
        if (params.get("dateFrom") != null) {
            sql += " AND eo.date >= ?";
            args.add(convertToDate(params.get("dateFrom")));
        }
        if (params.get("dateTo") != null) {
            sql += " AND eo.date <= ?";
            args.add(convertToDate(params.get("dateTo")));
        }
        sql += " ORDER BY eo.date DESC";
        return jdbcTemplate.queryForList(sql, args.toArray());
    }

    private String appendDateFilter(String sql, Map<String, Object> params, List<Object> args, String alias) {
        if (params.get("dateFrom") != null) {
            sql += " AND " + alias + ".created_at >= ?";
            args.add(convertToTimestamp(params.get("dateFrom")));
        }
        if (params.get("dateTo") != null) {
            sql += " AND " + alias + ".created_at <= ?";
            args.add(convertToTimestamp(params.get("dateTo")));
        }
        return sql;
    }

    private String appendWorkspaceFilter(String sql, Map<String, Object> params, List<Object> args, String alias) {
        if (params.get("workspaceId") != null) {
            sql += " AND " + alias + ".workspace_id = ?";
            args.add(params.get("workspaceId"));
        }
        return sql;
    }

    /**
     * 将日期参数转换为 java.sql.Timestamp，解决 PostgreSQL timestamp vs character varying 类型不匹配问题
     */
    private Timestamp convertToTimestamp(Object value) {
        if (value instanceof Timestamp ts) {
            return ts;
        }
        if (value instanceof java.util.Date date) {
            return new Timestamp(date.getTime());
        }
        if (value instanceof LocalDateTime ldt) {
            return Timestamp.valueOf(ldt);
        }
        if (value instanceof String s) {
            try {
                return Timestamp.valueOf(LocalDateTime.parse(s, DateTimeFormatter.ISO_LOCAL_DATE_TIME));
            } catch (Exception e1) {
                try {
                    return Timestamp.valueOf(LocalDate.parse(s, DateTimeFormatter.ISO_LOCAL_DATE).atStartOfDay());
                } catch (Exception e2) {
                    log.warn("Cannot parse date value '{}', attempting generic parse", s);
                    return Timestamp.valueOf(LocalDate.parse(s).atStartOfDay());
                }
            }
        }
        throw new IllegalArgumentException("Cannot convert to Timestamp: " + value);
    }

    /**
     * 将日期参数转换为 java.sql.Date，用于 DATE 类型列的比较
     */
    private java.sql.Date convertToDate(Object value) {
        if (value instanceof java.sql.Date date) {
            return date;
        }
        if (value instanceof LocalDate ld) {
            return java.sql.Date.valueOf(ld);
        }
        if (value instanceof String s) {
            try {
                return java.sql.Date.valueOf(LocalDate.parse(s, DateTimeFormatter.ISO_LOCAL_DATE));
            } catch (Exception e1) {
                log.warn("Cannot parse date value '{}', attempting generic parse", s);
                return java.sql.Date.valueOf(LocalDate.parse(s));
            }
        }
        throw new IllegalArgumentException("Cannot convert to Date: " + value);
    }
}
