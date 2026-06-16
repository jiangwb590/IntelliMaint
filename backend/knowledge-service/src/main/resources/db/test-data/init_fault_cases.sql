-- 制造业故障案例测试数据初始化脚本
-- 场景：某汽车零部件制造工厂的生产线设备故障

-- 1. 先确保有设备数据（如果equipment表存在）
-- 假设workspace_id为: 00000000-0000-0000-0000-000000000001

-- 2. 插入故障案例
INSERT INTO fault_cases (id, workspace_id, equipment_id, title, description, risk_level, status, sop_progress, created_at, updated_at)
VALUES
-- 案例1: 冲压机液压系统故障（已闭环）
(gen_random_uuid(),
 '00000000-0000-0000-0000-000000000001',
 gen_random_uuid(),
 '冲压机#3液压系统压力异常',
 '设备运行中液压压力突降至5MPa，低于正常工作压力8-10MPa，导致冲压力度不足，产品出现变形',
 'HIGH',
 'CLOSED',
 100,
 NOW() - INTERVAL '5 days',
 NOW() - INTERVAL '2 days'),

-- 案例2: 焊接机器人定位偏移（处理中）
(gen_random_uuid(),
 '00000000-0000-0000-0000-000000000001',
 gen_random_uuid(),
 '焊接机器人#2定位精度偏移',
 '焊接点位置偏移超过0.5mm，连续3个工件焊接位置不准确，可能影响车身强度',
 'HIGH',
 'IN_PROGRESS',
 60,
 NOW() - INTERVAL '2 days',
 NOW() - INTERVAL '1 hour'),

-- 案例3: 涂装线烘干炉温度波动（待验证）
(gen_random_uuid(),
 '00000000-0000-0000-0000-000000000001',
 gen_random_uuid(),
 '涂装线烘干炉#1温度控制异常',
 '烘干炉温度在180-220℃之间波动，标准温度应为200±5℃，导致漆面固化不均',
 'MEDIUM',
 'TO_VERIFY',
 80,
 NOW() - INTERVAL '1 day',
 NOW() - INTERVAL '2 hours'),

-- 案例4: 装配线传送带异响（待诊断）
(gen_random_uuid(),
 '00000000-0000-0000-0000-000000000001',
 gen_random_uuid(),
 '装配线传送带#5异常噪音',
 '传送带运行时出现间歇性金属摩擦声，疑似轴承磨损或链条松动',
 'MEDIUM',
 'PENDING_DIAGNOSIS',
 0,
 NOW() - INTERVAL '3 hours',
 NOW() - INTERVAL '3 hours'),

-- 案例5: 检测设备传感器故障（已闭环）
(gen_random_uuid(),
 '00000000-0000-0000-0000-000000000001',
 gen_random_uuid(),
 '尺寸检测仪#4传感器读数异常',
 '激光测距传感器读数偏差达0.2mm，超出±0.05mm精度要求，影响质量检测准确性',
 'HIGH',
 'CLOSED',
 100,
 NOW() - INTERVAL '7 days',
 NOW() - INTERVAL '5 days');
