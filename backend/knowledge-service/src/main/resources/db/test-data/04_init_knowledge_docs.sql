-- 插入设备维护知识文档
-- 这些知识会被用于RAG检索，生成更精准的SOP

INSERT INTO fault_knowledge_chunks (id, workspace_id, equipment_id, source_type, source_id, title, content, embedding, enabled, created_at)
VALUES
-- 冲压机维护知识
(gen_random_uuid(),
 '4425f619-0708-4616-8a3a-5a60eaf708f3',
 '11111111-1111-1111-1111-111111111111',
 'maintenance_doc',
 gen_random_uuid(),
 '冲压机液压系统维护规程',
 '液压系统维护要点：1.每日检查油位，保持在中位线以上；2.每1500小时更换液压油；3.定期检测油液污染度，NAS等级不超过9级；4.每年更换主密封圈；5.压力异常时先检查密封件和油质；6.系统压力标准8-10MPa',
 NULL,
 true,
 NOW()),

-- 焊接机器人维护知识
(gen_random_uuid(),
 '4425f619-0708-4616-8a3a-5a60eaf708f3',
 '22222222-2222-2222-2222-222222222222',
 'maintenance_doc',
 gen_random_uuid(),
 '焊接机器人精度维护手册',
 '机器人定位精度维护：1.每季度检查各轴减速器间隙；2.更换焊枪后必须重新标定TCP；3.使用激光跟踪仪定期校准；4.精度偏差>0.2mm立即停机；5.J3轴减速器易磨损需重点关注；6.定期进行零点校准',
 NULL,
 true,
 NOW());
