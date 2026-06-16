-- 添加缺失的字段到 workflow_templates 表
ALTER TABLE workflow_templates ADD COLUMN IF NOT EXISTS auto_trigger BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE workflow_templates ADD COLUMN IF NOT EXISTS fault_type VARCHAR(100);
ALTER TABLE workflow_templates ADD COLUMN IF NOT EXISTS severity VARCHAR(20);
ALTER TABLE workflow_templates ADD COLUMN IF NOT EXISTS version INTEGER NOT NULL DEFAULT 1;
ALTER TABLE workflow_templates ADD COLUMN IF NOT EXISTS enabled BOOLEAN NOT NULL DEFAULT true;
ALTER TABLE workflow_templates ADD COLUMN IF NOT EXISTS workspace_id UUID;
