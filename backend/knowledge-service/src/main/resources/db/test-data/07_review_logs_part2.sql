-- 案例7的复盘记录

INSERT INTO fault_action_log (id, workspace_id, fault_case_id, action, from_status, to_status, operator_id, remark, source_type, source_id, occurred_at)
VALUES
(gen_random_uuid(),
 '4425f619-0708-4616-8a3a-5a60eaf708f3',
 '11111111-2222-3333-4444-555555555555',
 'REVIEW_SUBMITTED',
 NULL,
 'CLOSED',
 'engineer_002',
 '根因:保护气体流量不足，实测12L/min低于标准15L/min。气体管路存在微小泄漏。焊接区域有油污残留。; 解决方案:1.修复气体管路泄漏点 2.调整流量至15L/min 3.清洁焊接区域 4.更换焊丝批次 5.重新设定焊接电流和速度; 预防措施:1.每班检查保护气流量 2.焊接前必须清洁工件表面 3.焊丝存储环境湿度<60% 4.定期检查气路密封性; 难度:3; 分类:OPERATION; 经验:焊接质量问题往往是多因素叠加。保护气不足是最常见原因，但工件清洁度同样重要。',
 'fault_case',
 '11111111-2222-3333-4444-555555555555',
 NOW() - INTERVAL '13 days'),

(gen_random_uuid(),
 '4425f619-0708-4616-8a3a-5a60eaf708f3',
 '11111111-2222-3333-4444-555555555555',
 'KNOWLEDGE_CREATED',
 NULL,
 'CLOSED',
 'system',
 '知识已沉淀: 分类=OPERATION, 难度=3',
 'knowledge',
 '11111111-2222-3333-4444-555555555555',
 NOW() - INTERVAL '13 days');
