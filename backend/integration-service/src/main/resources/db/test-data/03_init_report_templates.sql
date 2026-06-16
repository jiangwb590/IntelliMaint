-- 6个内置报表模板
-- 测试workspace: 4425f619-0708-4616-8a3a-5a60eaf708f3

INSERT INTO report_template (id, workspace_id, name, template_code, category, description, data_source, parameters_schema, layout_config, format, is_system, created_at, updated_at)
VALUES
-- 1. 维保工单月报
('a0000001-0000-0000-0000-000000000001', '4425f619-0708-4616-8a3a-5a60eaf708f3',
 '维保工单月报', 'MAINTENANCE_MONTHLY', 'MAINTENANCE',
 '汇总当月维保工单的完成情况、响应时长、异常工单统计等',
 'MAINTENANCE_WORKORDER',
 '{"properties":{"dateFrom":{"type":"string","title":"开始日期","format":"date"},"dateTo":{"type":"string","title":"结束日期","format":"date"},"equipmentId":{"type":"string","title":"设备ID"}},"required":["dateFrom","dateTo"]}',
 '{"sections":[{"type":"summary","title":"工单概览"},{"type":"chart","chartType":"bar","title":"工单状态分布"},{"type":"table","title":"工单明细"}]}',
 'PDF', true, NOW(), NOW()),

-- 2. 巡检记录周报
('a0000001-0000-0000-0000-000000000002', '4425f619-0708-4616-8a3a-5a60eaf708f3',
 '巡检记录周报', 'INSPECTION_WEEKLY', 'INSPECTION',
 '汇总本周巡检执行情况，包括完成率、异常发现、巡检覆盖率',
 'INSPECTION_RECORD',
 '{"properties":{"dateFrom":{"type":"string","title":"开始日期","format":"date"},"dateTo":{"type":"string","title":"结束日期","format":"date"}},"required":["dateFrom","dateTo"]}',
 '{"sections":[{"type":"summary","title":"巡检概览"},{"type":"chart","chartType":"pie","title":"巡检结果分布"},{"type":"table","title":"异常检查点列表"}]}',
 'PDF', true, NOW(), NOW()),

-- 3. 故障案例季报
('a0000001-0000-0000-0000-000000000003', '4425f619-0708-4616-8a3a-5a60eaf708f3',
 '故障案例季报', 'FAULT_QUARTERLY', 'MAINTENANCE',
 '季度故障案例统计，按设备类型、故障严重级别、闭环率等维度分析',
 'FAULT_CASE',
 '{"properties":{"dateFrom":{"type":"string","title":"开始日期","format":"date"},"dateTo":{"type":"string","title":"结束日期","format":"date"},"equipmentId":{"type":"string","title":"设备ID"}},"required":["dateFrom","dateTo"]}',
 '{"sections":[{"type":"summary","title":"故障概览"},{"type":"chart","chartType":"bar","title":"故障级别分布"},{"type":"chart","chartType":"line","title":"故障趋势"},{"type":"table","title":"故障明细"}]}',
 'XLSX', true, NOW(), NOW()),

-- 4. 设备状态总览
('a0000001-0000-0000-0000-000000000004', '4425f619-0708-4616-8a3a-5a60eaf708f3',
 '设备状态总览', 'EQUIPMENT_STATUS_REPORT', 'PERFORMANCE',
 '全厂设备运行状态总览，包括在线率、维保计划完成率、OEE指标',
 'EQUIPMENT_STATUS',
 '{"properties":{"type":{"type":"string","title":"设备类型"}}}',
 '{"sections":[{"type":"summary","title":"设备概览"},{"type":"chart","chartType":"gauge","title":"OEE指标"},{"type":"table","title":"设备状态列表"}]}',
 'HTML', true, NOW(), NOW()),

-- 5. 合规审计报告
('a0000001-0000-0000-0000-000000000005', '4425f619-0708-4616-8a3a-5a60eaf708f3',
 '合规审计报告', 'COMPLIANCE_AUDIT_REPORT', 'COMPLIANCE',
 'ISO 55001 合规审计结果报告，包含各项条款的合规评分与改进建议',
 'COMPLIANCE_AUDIT',
 '{"properties":{"dateFrom":{"type":"string","title":"审计开始日期","format":"date"},"dateTo":{"type":"string","title":"审计结束日期","format":"date"}},"required":["dateFrom","dateTo"]}',
 '{"sections":[{"type":"summary","title":"审计概览"},{"type":"table","title":"合规评分明细"},{"type":"list","title":"改进建议"}]}',
 'PDF', true, NOW(), NOW()),

-- 6. 绩效KPI报表
('a0000001-0000-0000-0000-000000000006', '4425f619-0708-4616-8a3a-5a60eaf708f3',
 '绩效KPI报表', 'PERFORMANCE_KPI_REPORT', 'PERFORMANCE',
 '设备综合效率(OEE)绩效报表，按产线/设备维度分解可用率、性能率、质量率',
 'PERFORMANCE_KPI',
 '{"properties":{"dateFrom":{"type":"string","title":"开始日期","format":"date"},"dateTo":{"type":"string","title":"结束日期","format":"date"},"equipmentId":{"type":"string","title":"设备ID"}},"required":["dateFrom","dateTo"]}',
 '{"sections":[{"type":"summary","title":"KPI概览"},{"type":"chart","chartType":"gauge","title":"OEE总览"},{"type":"chart","chartType":"bar","title":"三率分解"},{"type":"table","title":"设备KPI明细"}]}',
 'PDF', true, NOW(), NOW());
