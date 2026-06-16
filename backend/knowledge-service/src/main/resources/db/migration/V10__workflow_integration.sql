-- ============================================================
-- V10: 工作流与多智能体整合 - 数据库结构扩展
-- ============================================================

-- 1. fault_case 表扩展：工作流 & 诊断相关字段
ALTER TABLE fault_case
    ADD COLUMN IF NOT EXISTS workflow_execution_id  UUID,
    ADD COLUMN IF NOT EXISTS diagnosis_confidence   DECIMAL(3,2),
    ADD COLUMN IF NOT EXISTS diagnosis_explanation  TEXT,
    ADD COLUMN IF NOT EXISTS agent_call_chain       JSONB,
    ADD COLUMN IF NOT EXISTS diagnosis_rating       INTEGER;

COMMENT ON COLUMN fault_case.workflow_execution_id  IS '关联的工作流执行实例ID';
COMMENT ON COLUMN fault_case.diagnosis_confidence   IS '多智能体诊断置信度 0.00-1.00';
COMMENT ON COLUMN fault_case.diagnosis_explanation  IS '置信度可解释性说明';
COMMENT ON COLUMN fault_case.agent_call_chain       IS '智能体调用链（含证据链），用于前端溯源可视化';
COMMENT ON COLUMN fault_case.diagnosis_rating       IS '用户对诊断结果的评分 1-5';

-- 2. 故障工作流模板表
CREATE TABLE IF NOT EXISTS fault_workflow_templates (
    id                  UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id        UUID        NOT NULL,
    name                VARCHAR(200) NOT NULL,
    description         TEXT,
    fault_type          VARCHAR(100),
    severity            VARCHAR(20),
    auto_trigger        BOOLEAN     NOT NULL DEFAULT false,
    workflow_definition JSONB       NOT NULL,
    version             INTEGER     NOT NULL DEFAULT 1,
    enabled             BOOLEAN     NOT NULL DEFAULT true,
    created_at          TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE  fault_workflow_templates                  IS '故障处理工作流模板';
COMMENT ON COLUMN fault_workflow_templates.fault_type       IS '匹配的故障类型，NULL 表示通用模板';
COMMENT ON COLUMN fault_workflow_templates.severity         IS '匹配的严重程度 HIGH/MEDIUM/LOW，NULL 表示不限';
COMMENT ON COLUMN fault_workflow_templates.auto_trigger     IS '建案后是否自动触发工作流';
COMMENT ON COLUMN fault_workflow_templates.workflow_definition IS '工作流节点定义 JSON';
COMMENT ON COLUMN fault_workflow_templates.version          IS '模板版本号，运行中实例保留原版本';

CREATE INDEX IF NOT EXISTS idx_fault_wf_templates_workspace
    ON fault_workflow_templates (workspace_id);
CREATE INDEX IF NOT EXISTS idx_fault_wf_templates_type_severity
    ON fault_workflow_templates (workspace_id, fault_type, severity);

-- 3. 诊断置信度动态阈值配置表
CREATE TABLE IF NOT EXISTS diagnosis_threshold_config (
    id                          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id                UUID        NOT NULL,
    fault_type                  VARCHAR(100) NOT NULL,
    auto_execute_threshold      DECIMAL(3,2) NOT NULL DEFAULT 0.80,
    human_approval_threshold    DECIMAL(3,2) NOT NULL DEFAULT 0.50,
    description                 VARCHAR(200),
    updated_at                  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_threshold_workspace_faulttype UNIQUE (workspace_id, fault_type)
);

COMMENT ON TABLE  diagnosis_threshold_config                            IS '多智能体诊断决策路径阈值配置';
COMMENT ON COLUMN diagnosis_threshold_config.auto_execute_threshold     IS '高于此值自动执行 SOP';
COMMENT ON COLUMN diagnosis_threshold_config.human_approval_threshold   IS '高于此值转人工审批，低于则触发复诊';
COMMENT ON COLUMN diagnosis_threshold_config.fault_type                 IS 'DEFAULT 为全局兜底配置';

CREATE INDEX IF NOT EXISTS idx_threshold_config_workspace
    ON diagnosis_threshold_config (workspace_id);

-- 初始化默认阈值配置（使用一个固定的系统 workspace_id 占位，实际按 workspace 隔离）
-- 各业务初始化时可调用接口写入自己 workspace 的配置
INSERT INTO diagnosis_threshold_config (id, fault_type, auto_execute_threshold, human_approval_threshold, description, workspace_id)
VALUES
    (gen_random_uuid(), 'DEFAULT',                    0.80, 0.50, '全局兜底阈值',           gen_random_uuid()),
    (gen_random_uuid(), 'COOLING_LUBRICATION_SYSTEM', 0.75, 0.45, '冷却润滑系统，风险较低', gen_random_uuid()),
    (gen_random_uuid(), 'CUTTING_FLUID_CONCENTRATION',0.75, 0.45, '切削液浓度，风险较低',   gen_random_uuid()),
    (gen_random_uuid(), 'HYDRAULIC_PRESSURE',         0.82, 0.55, '液压压力异常',           gen_random_uuid()),
    (gen_random_uuid(), 'SPINDLE_OVERHEAT',           0.85, 0.60, '主轴过热，高风险',       gen_random_uuid()),
    (gen_random_uuid(), 'ELECTRICAL_FAULT',           0.88, 0.70, '电气故障，高风险',       gen_random_uuid()),
    (gen_random_uuid(), 'SAFETY_CRITICAL',            0.90, 0.80, '安全相关，必须人工确认', gen_random_uuid())
ON CONFLICT DO NOTHING;

-- 4. 智能体执行记录表（诊断链路可视化 & 溯源）
CREATE TABLE IF NOT EXISTS agent_execution_logs (
    id                  UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    fault_case_id       UUID        NOT NULL,
    workspace_id        UUID        NOT NULL,
    agent_name          VARCHAR(100) NOT NULL,
    agent_type          VARCHAR(50),
    input_data          JSONB,
    output_data         JSONB,
    evidence            JSONB,
    confidence          DECIMAL(3,2),
    execution_time_ms   INTEGER,
    debate_round        INTEGER     NOT NULL DEFAULT 0,
    status              VARCHAR(20) NOT NULL DEFAULT 'success',
    error_message       TEXT,
    created_at          TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE  agent_execution_logs              IS '多智能体诊断执行记录，支持链路可视化和溯源';
COMMENT ON COLUMN agent_execution_logs.evidence     IS '证据链：[{type, source, excerpt, similarity}]';
COMMENT ON COLUMN agent_execution_logs.debate_round IS '所属辩论轮次，0 表示初始诊断';

CREATE INDEX IF NOT EXISTS idx_agent_exec_logs_case
    ON agent_execution_logs (fault_case_id);
CREATE INDEX IF NOT EXISTS idx_agent_exec_logs_workspace_case
    ON agent_execution_logs (workspace_id, fault_case_id);
