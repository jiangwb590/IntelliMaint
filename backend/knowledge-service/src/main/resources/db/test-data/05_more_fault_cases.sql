-- 插入更多故障案例用于测试

INSERT INTO fault_case (id, workspace_id, equipment_id, title, description, risk_level, status, sop_progress, sop_steps, created_at, updated_at)
VALUES
-- 案例6: 冲压机噪音异常
('ffffffff-ffff-ffff-ffff-ffffffffffff',
 '4425f619-0708-4616-8a3a-5a60eaf708f3',
 '11111111-1111-1111-1111-111111111111',
 '冲压机#3异常噪音',
 '设备运行时出现周期性金属撞击声，频率约2Hz，疑似飞轮轴承松动',
 'MEDIUM',
 'CLOSED',
 100,
 '[{"text":"停机检查飞轮","done":true},{"text":"检查轴承间隙","done":true},{"text":"更换轴承","done":true},{"text":"动平衡测试","done":true}]'::jsonb,
 NOW() - INTERVAL '10 days',
 NOW() - INTERVAL '8 days'),

-- 案例7: 焊接机器人焊缝质量问题
('11111111-2222-3333-4444-555555555555',
 '4425f619-0708-4616-8a3a-5a60eaf708f3',
 '22222222-2222-2222-2222-222222222222',
 '焊接机器人#2焊缝气孔超标',
 '连续5个工件焊缝X光检测发现气孔，气孔率达3%，超过1%标准',
 'HIGH',
 'CLOSED',
 100,
 '[{"text":"检查保护气流量","done":true},{"text":"检查焊丝质量","done":true},{"text":"调整焊接参数","done":true},{"text":"清理焊接区域","done":true},{"text":"试焊验证","done":true}]'::jsonb,
 NOW() - INTERVAL '15 days',
 NOW() - INTERVAL '13 days');
