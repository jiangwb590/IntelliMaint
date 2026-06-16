-- 插入案例复盘记录（通过操作日志记录）

INSERT INTO fault_action_log (id, workspace_id, fault_case_id, action, from_status, to_status, operator_id, remark, source_type, source_id, occurred_at)
VALUES
-- 案例6的复盘记录
(gen_random_uuid(),
 '4425f619-0708-4616-8a3a-5a60eaf708f3',
 'ffffffff-ffff-ffff-ffff-ffffffffffff',
 'REVIEW_SUBMITTED',
 NULL,
 'CLOSED',
 'engineer_001',
 '根因:飞轮轴承内圈磨损，径向间隙达0.3mm，超过0.1mm标准。长期高速运转导致疲劳磨损。; 解决方案:1.更换NSK深沟球轴承 2.检查飞轮动平衡 3.调整轴承预紧力 4.试运行2小时无异常; 预防措施:1.轴承纳入每6个月定期检查 2.监测振动频谱，异常立即停机 3.使用原厂推荐型号轴承; 难度:2; 分类:EQUIPMENT; 经验:轴承磨损是渐进性故障，振动监测可提前发现。更换轴承时必须检查配合面，避免二次损坏。',
 'fault_case',
 'ffffffff-ffff-ffff-ffff-ffffffffffff',
 NOW() - INTERVAL '8 days'),

(gen_random_uuid(),
 '4425f619-0708-4616-8a3a-5a60eaf708f3',
 'ffffffff-ffff-ffff-ffff-ffffffffffff',
 'KNOWLEDGE_CREATED',
 NULL,
 'CLOSED',
 'system',
 '知识已沉淀: 分类=EQUIPMENT, 难度=2',
 'knowledge',
 'ffffffff-ffff-ffff-ffff-ffffffffffff',
 NOW() - INTERVAL '8 days');
