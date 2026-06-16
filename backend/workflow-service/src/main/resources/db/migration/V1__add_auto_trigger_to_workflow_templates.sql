-- 添加 auto_trigger 字段到 workflow_templates 表
ALTER TABLE workflow_templates
ADD COLUMN IF NOT EXISTS auto_trigger BOOLEAN NOT NULL DEFAULT false;

-- 添加 fault_type 字段（如果不存在）
ALTER TABLE workflow_templates
ADD COLUMN IF NOT EXISTS fault_type VARCHAR(100);

-- 添加 severity 字段（如果不存在）
ALTER TABLE workflow_templates
ADD COLUMN IF NOT EXISTS severity VARCHAR(20);

-- 添加 version 字段（如果不存在）
ALTER TABLE workflow_templates
ADD COLUMN IF NOT EXISTS version INTEGER NOT NULL DEFAULT 1;

-- 添加 enabled 字段（如果不存在）
ALTER TABLE workflow_templates
ADD COLUMN IF NOT EXISTS enabled BOOLEAN NOT NULL DEFAULT true;

-- 添加 workspace_id 字段（如果不存在）
ALTER TABLE workflow_templates
ADD COLUMN IF NOT EXISTS workspace_id UUID;
