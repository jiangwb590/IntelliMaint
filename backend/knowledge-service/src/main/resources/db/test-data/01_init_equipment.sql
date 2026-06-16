-- 完整测试数据初始化脚本
-- workspace_id: 4425f619-0708-4616-8a3a-5a60eaf708f3

-- 插入设备数据
INSERT INTO equipment (id, workspace_id, name, equipment_code, status, location, manufacturer, model, fault_count, created_at, updated_at)
VALUES
('11111111-1111-1111-1111-111111111111', '4425f619-0708-4616-8a3a-5a60eaf708f3', '冲压机#3', 'PRESS-003', 'RUNNING', '冲压车间A区', '德国舒勒', 'SPR-3000', 0, NOW(), NOW()),
('22222222-2222-2222-2222-222222222222', '4425f619-0708-4616-8a3a-5a60eaf708f3', '焊接机器人#2', 'WELD-002', 'RUNNING', '焊接车间B区', '日本发那科', 'R-2000iC', 0, NOW(), NOW()),
('33333333-3333-3333-3333-333333333333', '4425f619-0708-4616-8a3a-5a60eaf708f3', '烘干炉#1', 'OVEN-001', 'RUNNING', '涂装车间C区', '意大利杜尔', 'DH-500', 0, NOW(), NOW()),
('44444444-4444-4444-4444-444444444444', '4425f619-0708-4616-8a3a-5a60eaf708f3', '传送带#5', 'CONV-005', 'RUNNING', '装配车间D区', '国产', 'CB-200', 0, NOW(), NOW()),
('55555555-5555-5555-5555-555555555555', '4425f619-0708-4616-8a3a-5a60eaf708f3', '尺寸检测仪#4', 'INSP-004', 'RUNNING', '质检车间E区', '德国蔡司', 'CONTURA-G2', 0, NOW(), NOW())
ON CONFLICT (id) DO NOTHING;
