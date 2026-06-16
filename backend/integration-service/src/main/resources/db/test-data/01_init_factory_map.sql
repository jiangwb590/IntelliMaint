-- ============================================================
-- 车间地图种子数据
-- workspace_id: 4425f619-0708-4616-8a3a-5a60eaf708f3
-- 配合 01_init_equipment.sql 中的 5 台设备
-- ============================================================

-- 1. 车间数据（3个车间）
INSERT INTO workshop (id, workspace_id, name, workshop_code, description, floor_plan_svg, floor_plan_width, floor_plan_height, sort_order, created_at, updated_at)
VALUES
-- 冲压焊接联合车间
('a0000000-0000-0000-0000-000000000001', '4425f619-0708-4616-8a3a-5a60eaf708f3', '冲压焊接车间', 'WS-PW',
 '冲压与焊接联合生产线车间',
 '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1200 800"><rect x="0" y="0" width="1200" height="800" fill="#f5f5f5"/><rect x="40" y="40" width="540" height="340" rx="8" fill="#e6f7ff" stroke="#91d5ff" stroke-width="2"/><text x="310" y="75" text-anchor="middle" font-size="18" fill="#1890ff" font-weight="bold">A区 - 冲压线</text><rect x="40" y="420" width="540" height="340" rx="8" fill="#fff7e6" stroke="#ffd591" stroke-width="2"/><text x="310" y="455" text-anchor="middle" font-size="18" fill="#fa8c16" font-weight="bold">B区 - 焊接线</text><rect x="620" y="40" width="540" height="720" rx="8" fill="#f6ffed" stroke="#b7eb8f" stroke-width="2"/><text x="890" y="75" text-anchor="middle" font-size="18" fill="#52c41a" font-weight="bold">C区 - 物料通道</text><line x1="600" y1="40" x2="600" y2="760" stroke="#d9d9d9" stroke-width="2" stroke-dasharray="8,4"/></svg>',
 1200, 800, 1, NOW(), NOW()),

-- 涂装质检车间
('a0000000-0000-0000-0000-000000000002', '4425f619-0708-4616-8a3a-5a60eaf708f3', '涂装质检车间', 'WS-PQ',
 '涂装与质量检测联合车间',
 '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1200 800"><rect x="0" y="0" width="1200" height="800" fill="#f5f5f5"/><rect x="40" y="40" width="1120" height="350" rx="8" fill="#fff1f0" stroke="#ffa39e" stroke-width="2"/><text x="600" y="75" text-anchor="middle" font-size="18" fill="#f5222d" font-weight="bold">C区 - 涂装线</text><rect x="40" y="420" width="540" height="340" rx="8" fill="#f9f0ff" stroke="#d3adf7" stroke-width="2"/><text x="310" y="455" text-anchor="middle" font-size="18" fill="#722ed1" font-weight="bold">D区 - 质检区</text><rect x="620" y="420" width="540" height="340" rx="8" fill="#e6fffb" stroke="#87e8de" stroke-width="2"/><text x="890" y="455" text-anchor="middle" font-size="18" fill="#13c2c2" font-weight="bold">E区 - 包装区</text></svg>',
 1200, 800, 2, NOW(), NOW()),

-- 装配车间
('a0000000-0000-0000-0000-000000000003', '4425f619-0708-4616-8a3a-5a60eaf708f3', '装配车间', 'WS-ASM',
 '总装与调试生产线',
 '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1200 800"><rect x="0" y="0" width="1200" height="800" fill="#f5f5f5"/><rect x="40" y="40" width="1120" height="720" rx="8" fill="#fffbe6" stroke="#ffe58f" stroke-width="2"/><text x="600" y="75" text-anchor="middle" font-size="18" fill="#faad14" font-weight="bold">D区 - 装配线</text><line x1="40" y1="400" x2="1160" y2="400" stroke="#d9d9d9" stroke-width="2" stroke-dasharray="8,4"/><text x="600" y="435" text-anchor="middle" font-size="14" fill="#8c8c8c">调试工位</text></svg>',
 1200, 800, 3, NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

-- 2. 楼层数据（每个车间1层）
INSERT INTO floor (id, workspace_id, workshop_id, name, floor_number, floor_plan_svg, floor_plan_width, floor_plan_height, sort_order, created_at, updated_at)
VALUES
('b0000000-0000-0000-0000-000000000001', '4425f619-0708-4616-8a3a-5a60eaf708f3', 'a0000000-0000-0000-0000-000000000001',
 '1F', 1,
 '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1200 800"><rect x="0" y="0" width="1200" height="800" fill="#f5f5f5"/><rect x="40" y="40" width="540" height="340" rx="8" fill="#e6f7ff" stroke="#91d5ff" stroke-width="2"/><text x="310" y="75" text-anchor="middle" font-size="18" fill="#1890ff" font-weight="bold">A区 - 冲压线</text><rect x="40" y="420" width="540" height="340" rx="8" fill="#fff7e6" stroke="#ffd591" stroke-width="2"/><text x="310" y="455" text-anchor="middle" font-size="18" fill="#fa8c16" font-weight="bold">B区 - 焊接线</text><rect x="620" y="40" width="540" height="720" rx="8" fill="#f6ffed" stroke="#b7eb8f" stroke-width="2"/><text x="890" y="75" text-anchor="middle" font-size="18" fill="#52c41a" font-weight="bold">C区 - 物料通道</text><line x1="600" y1="40" x2="600" y2="760" stroke="#d9d9d9" stroke-width="2" stroke-dasharray="8,4"/></svg>',
 1200, 800, 1, NOW(), NOW()),

('b0000000-0000-0000-0000-000000000002', '4425f619-0708-4616-8a3a-5a60eaf708f3', 'a0000000-0000-0000-0000-000000000002',
 '1F', 1,
 '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1200 800"><rect x="0" y="0" width="1200" height="800" fill="#f5f5f5"/><rect x="40" y="40" width="1120" height="350" rx="8" fill="#fff1f0" stroke="#ffa39e" stroke-width="2"/><text x="600" y="75" text-anchor="middle" font-size="18" fill="#f5222d" font-weight="bold">C区 - 涂装线</text><rect x="40" y="420" width="540" height="340" rx="8" fill="#f9f0ff" stroke="#d3adf7" stroke-width="2"/><text x="310" y="455" text-anchor="middle" font-size="18" fill="#722ed1" font-weight="bold">D区 - 质检区</text><rect x="620" y="420" width="540" height="340" rx="8" fill="#e6fffb" stroke="#87e8de" stroke-width="2"/><text x="890" y="455" text-anchor="middle" font-size="18" fill="#13c2c2" font-weight="bold">E区 - 包装区</text></svg>',
 1200, 800, 1, NOW(), NOW()),

('b0000000-0000-0000-0000-000000000003', '4425f619-0708-4616-8a3a-5a60eaf708f3', 'a0000000-0000-0000-0000-000000000003',
 '1F', 1,
 '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1200 800"><rect x="0" y="0" width="1200" height="800" fill="#f5f5f5"/><rect x="40" y="40" width="1120" height="720" rx="8" fill="#fffbe6" stroke="#ffe58f" stroke-width="2"/><text x="600" y="75" text-anchor="middle" font-size="18" fill="#faad14" font-weight="bold">D区 - 装配线</text><line x1="40" y1="400" x2="1160" y2="400" stroke="#d9d9d9" stroke-width="2" stroke-dasharray="8,4"/><text x="600" y="435" text-anchor="middle" font-size="14" fill="#8c8c8c">调试工位</text></svg>',
 1200, 800, 1, NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

-- 3. 设备地图位置（5台设备，对应 01_init_equipment.sql）
-- 冲压机#3 -> 冲压焊接车间 1F，A区
-- 焊接机器人#2 -> 冲压焊接车间 1F，B区
-- 烘干炉#1 -> 涂装质检车间 1F，C区
-- 传送带#5 -> 装配车间 1F，D区
-- 尺寸检测仪#4 -> 涂装质检车间 1F，D区
INSERT INTO equipment_map_position (id, workspace_id, floor_id, equipment_id, equipment_code, equipment_name, position_x, position_y, marker_size, marker_type, rotation, zone_label, created_at, updated_at)
VALUES
-- 冲压机#3 - A区冲压线中心位置
('c0000000-0000-0000-0000-000000000001', '4425f619-0708-4616-8a3a-5a60eaf708f3',
 'b0000000-0000-0000-0000-000000000001', '11111111-1111-1111-1111-111111111111',
 'PRESS-003', '冲压机#3', 30.0, 35.0, 28, 'MACHINE', 0, 'A区-冲压线', NOW(), NOW()),

-- 焊接机器人#2 - B区焊接线中心位置
('c0000000-0000-0000-0000-000000000002', '4425f619-0708-4616-8a3a-5a60eaf708f3',
 'b0000000-0000-0000-0000-000000000001', '22222222-2222-2222-2222-222222222222',
 'WELD-002', '焊接机器人#2', 30.0, 70.0, 28, 'ROBOT', 0, 'B区-焊接线', NOW(), NOW()),

-- 烘干炉#1 - C区涂装线中心位置
('c0000000-0000-0000-0000-000000000003', '4425f619-0708-4616-8a3a-5a60eaf708f3',
 'b0000000-0000-0000-0000-000000000002', '33333333-3333-3333-3333-333333333333',
 'OVEN-001', '烘干炉#1', 50.0, 30.0, 28, 'MACHINE', 0, 'C区-涂装线', NOW(), NOW()),

-- 传送带#5 - D区装配线
('c0000000-0000-0000-0000-000000000004', '4425f619-0708-4616-8a3a-5a60eaf708f3',
 'b0000000-0000-0000-0000-000000000003', '44444444-4444-4444-4444-444444444444',
 'CONV-005', '传送带#5', 50.0, 50.0, 24, 'CONVEYOR', 0, 'D区-装配线', NOW(), NOW()),

-- 尺寸检测仪#4 - D区质检区
('c0000000-0000-0000-0000-000000000005', '4425f619-0708-4616-8a3a-5a60eaf708f3',
 'b0000000-0000-0000-0000-000000000002', '55555555-5555-5555-5555-555555555555',
 'INSP-004', '尺寸检测仪#4', 30.0, 70.0, 24, 'CNC', 0, 'D区-质检区', NOW(), NOW())
ON CONFLICT (id) DO NOTHING;
