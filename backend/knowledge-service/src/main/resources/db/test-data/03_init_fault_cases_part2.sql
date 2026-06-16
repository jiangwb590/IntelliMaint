-- 插入更多故障案例

INSERT INTO fault_case (id, workspace_id, equipment_id, title, description, risk_level, status, sop_progress, sop_steps, created_at, updated_at)
VALUES
-- 案例3: 涂装线烘干炉温度波动（待验证）
('cccccccc-cccc-cccc-cccc-cccccccccccc',
 '4425f619-0708-4616-8a3a-5a60eaf708f3',
 '33333333-3333-3333-3333-333333333333',
 '涂装线烘干炉#1温度控制异常',
 '烘干炉温度在180-220℃之间波动，标准温度应为200±5℃，导致漆面固化不均',
 'MEDIUM',
 'TO_VERIFY',
 80,
 '[{"text":"检查温控器设定值","done":true},{"text":"检查加热元件工作状态","done":true},{"text":"更换温度传感器","done":true},{"text":"PID参数调优","done":true},{"text":"连续监测温度稳定性","done":false}]'::jsonb,
 NOW() - INTERVAL '1 day',
 NOW() - INTERVAL '2 hours'),

-- 案例4: 装配线传送带异响（待诊断）
('dddddddd-dddd-dddd-dddd-dddddddddddd',
 '4425f619-0708-4616-8a3a-5a60eaf708f3',
 '44444444-4444-4444-4444-444444444444',
 '装配线传送带#5异常噪音',
 '传送带运行时出现间歇性金属摩擦声，疑似轴承磨损或链条松动',
 'MEDIUM',
 'PENDING_DIAGNOSIS',
 0,
 '[]'::jsonb,
 NOW() - INTERVAL '3 hours',
 NOW() - INTERVAL '3 hours'),

-- 案例5: 检测设备传感器故障（已闭环）
('eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee',
 '4425f619-0708-4616-8a3a-5a60eaf708f3',
 '55555555-5555-5555-5555-555555555555',
 '尺寸检测仪#4传感器读数异常',
 '激光测距传感器读数偏差达0.2mm，超出±0.05mm精度要求，影响质量检测准确性',
 'HIGH',
 'CLOSED',
 100,
 '[{"text":"清洁传感器镜头","done":true},{"text":"检查传感器供电电压","done":true},{"text":"重新校准传感器","done":true},{"text":"标准件验证精度","done":true}]'::jsonb,
 NOW() - INTERVAL '7 days',
 NOW() - INTERVAL '5 days');
