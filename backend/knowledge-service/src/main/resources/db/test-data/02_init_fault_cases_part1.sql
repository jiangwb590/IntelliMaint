-- 插入故障案例数据（表名：fault_case）

INSERT INTO fault_case (id, workspace_id, equipment_id, title, description, risk_level, status, sop_progress, sop_steps, created_at, updated_at)
VALUES
-- 案例1: 冲压机液压系统故障（已闭环）
('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa',
 '4425f619-0708-4616-8a3a-5a60eaf708f3',
 '11111111-1111-1111-1111-111111111111',
 '冲压机#3液压系统压力异常',
 '设备运行中液压压力突降至5MPa，低于正常工作压力8-10MPa，导致冲压力度不足，产品出现变形',
 'HIGH',
 'CLOSED',
 100,
 '[{"text":"检查液压油位和油质","done":true},{"text":"检查液压泵工作状态","done":true},{"text":"检查压力传感器","done":true},{"text":"更换老化密封件","done":true},{"text":"系统压力测试","done":true}]'::jsonb,
 NOW() - INTERVAL '5 days',
 NOW() - INTERVAL '2 days'),

-- 案例2: 焊接机器人定位偏移（处理中）
('bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb',
 '4425f619-0708-4616-8a3a-5a60eaf708f3',
 '22222222-2222-2222-2222-222222222222',
 '焊接机器人#2定位精度偏移',
 '焊接点位置偏移超过0.5mm，连续3个工件焊接位置不准确，可能影响车身强度',
 'HIGH',
 'IN_PROGRESS',
 60,
 '[{"text":"检查机器人零点位置","done":true},{"text":"校准TCP工具坐标","done":true},{"text":"检查减速器间隙","done":true},{"text":"重新示教焊接路径","done":false},{"text":"焊接质量验证","done":false}]'::jsonb,
 NOW() - INTERVAL '2 days',
 NOW() - INTERVAL '1 hour');
