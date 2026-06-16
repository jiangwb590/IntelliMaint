-- 故障工作流模板库初始化
-- 向 workflow_templates 表插入 5 条故障处理模板

INSERT INTO workflow_templates (
    id,
    workspace_id,
    name,
    description,
    category,
    definition,
    node_count,
    is_public,
    fault_type,
    severity,
    auto_trigger,
    version,
    enabled,
    status,
    use_count,
    like_count,
    sort_order,
    created_at,
    updated_at
) VALUES
(
    gen_random_uuid(),
    gen_random_uuid(),
    '冷却润滑系统故障处理',
    '适用于冷却润滑系统故障的自动化诊断与处理流程，含多智能体诊断、置信度决策、人工审批和SOP执行',
    'fault',
    '{
  "nodes": [
    {"id": "start", "type": "start", "name": "开始"},
    {"id": "diagnosis", "type": "fault-diagnosis", "name": "多智能体诊断"},
    {"id": "decision", "type": "confidence-decision", "name": "置信度决策"},
    {"id": "approval", "type": "human-approval", "name": "人工审批"},
    {"id": "sop", "type": "llm", "name": "SOP执行"},
    {"id": "end", "type": "end", "name": "结束"}
  ],
  "edges": [
    {"from": "start", "to": "diagnosis"},
    {"from": "diagnosis", "to": "decision"},
    {"from": "decision", "to": "approval", "condition": "nextPath == ''approval''"},
    {"from": "decision", "to": "sop", "condition": "nextPath == ''auto''"},
    {"from": "approval", "to": "sop"},
    {"from": "sop", "to": "end"}
  ]
}',
    6,
    true,
    'COOLING_LUBRICATION_SYSTEM',
    NULL,
    true,
    1,
    true,
    'published',
    0,
    0,
    10,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    gen_random_uuid(),
    gen_random_uuid(),
    '切削液浓度异常处理',
    '适用于切削液浓度异常故障的自动化诊断与处理流程，含多智能体诊断、置信度决策、人工审批和SOP执行',
    'fault',
    '{
  "nodes": [
    {"id": "start", "type": "start", "name": "开始"},
    {"id": "diagnosis", "type": "fault-diagnosis", "name": "多智能体诊断"},
    {"id": "decision", "type": "confidence-decision", "name": "置信度决策"},
    {"id": "approval", "type": "human-approval", "name": "人工审批"},
    {"id": "sop", "type": "llm", "name": "SOP执行"},
    {"id": "end", "type": "end", "name": "结束"}
  ],
  "edges": [
    {"from": "start", "to": "diagnosis"},
    {"from": "diagnosis", "to": "decision"},
    {"from": "decision", "to": "approval", "condition": "nextPath == ''approval''"},
    {"from": "decision", "to": "sop", "condition": "nextPath == ''auto''"},
    {"from": "approval", "to": "sop"},
    {"from": "sop", "to": "end"}
  ]
}',
    6,
    true,
    'CUTTING_FLUID_CONCENTRATION',
    NULL,
    true,
    1,
    true,
    'published',
    0,
    0,
    20,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    gen_random_uuid(),
    gen_random_uuid(),
    '液压系统压力异常处理',
    '适用于液压系统压力异常故障的自动化诊断与处理流程，含多智能体诊断、置信度决策、人工审批和SOP执行',
    'fault',
    '{
  "nodes": [
    {"id": "start", "type": "start", "name": "开始"},
    {"id": "diagnosis", "type": "fault-diagnosis", "name": "多智能体诊断"},
    {"id": "decision", "type": "confidence-decision", "name": "置信度决策"},
    {"id": "approval", "type": "human-approval", "name": "人工审批"},
    {"id": "sop", "type": "llm", "name": "SOP执行"},
    {"id": "end", "type": "end", "name": "结束"}
  ],
  "edges": [
    {"from": "start", "to": "diagnosis"},
    {"from": "diagnosis", "to": "decision"},
    {"from": "decision", "to": "approval", "condition": "nextPath == ''approval''"},
    {"from": "decision", "to": "sop", "condition": "nextPath == ''auto''"},
    {"from": "approval", "to": "sop"},
    {"from": "sop", "to": "end"}
  ]
}',
    6,
    true,
    'HYDRAULIC_PRESSURE',
    NULL,
    true,
    1,
    true,
    'published',
    0,
    0,
    30,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    gen_random_uuid(),
    gen_random_uuid(),
    '主轴过热处理',
    '适用于主轴过热高危故障，需人工确认后执行SOP，含多智能体诊断、置信度决策、强制人工审批和SOP执行',
    'fault',
    '{
  "nodes": [
    {"id": "start", "type": "start", "name": "开始"},
    {"id": "diagnosis", "type": "fault-diagnosis", "name": "多智能体诊断"},
    {"id": "decision", "type": "confidence-decision", "name": "置信度决策"},
    {"id": "approval", "type": "human-approval", "name": "人工审批"},
    {"id": "sop", "type": "llm", "name": "SOP执行"},
    {"id": "end", "type": "end", "name": "结束"}
  ],
  "edges": [
    {"from": "start", "to": "diagnosis"},
    {"from": "diagnosis", "to": "decision"},
    {"from": "decision", "to": "approval", "condition": "nextPath == ''approval''"},
    {"from": "decision", "to": "sop", "condition": "nextPath == ''auto''"},
    {"from": "approval", "to": "sop"},
    {"from": "sop", "to": "end"}
  ]
}',
    6,
    true,
    'SPINDLE_OVERHEAT',
    'HIGH',
    false,
    1,
    true,
    'published',
    0,
    0,
    40,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    gen_random_uuid(),
    gen_random_uuid(),
    '通用故障处理流程',
    '兜底通用故障处理模板，适用于未匹配到专用模板的所有故障类型，需人工确认触发',
    'fault',
    '{
  "nodes": [
    {"id": "start", "type": "start", "name": "开始"},
    {"id": "diagnosis", "type": "fault-diagnosis", "name": "多智能体诊断"},
    {"id": "decision", "type": "confidence-decision", "name": "置信度决策"},
    {"id": "approval", "type": "human-approval", "name": "人工审批"},
    {"id": "sop", "type": "llm", "name": "SOP执行"},
    {"id": "end", "type": "end", "name": "结束"}
  ],
  "edges": [
    {"from": "start", "to": "diagnosis"},
    {"from": "diagnosis", "to": "decision"},
    {"from": "decision", "to": "approval", "condition": "nextPath == ''approval''"},
    {"from": "decision", "to": "sop", "condition": "nextPath == ''auto''"},
    {"from": "approval", "to": "sop"},
    {"from": "sop", "to": "end"}
  ]
}',
    6,
    true,
    NULL,
    NULL,
    false,
    1,
    true,
    'published',
    0,
    0,
    100,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);
