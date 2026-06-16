-- 创建工作流版本表
CREATE TABLE IF NOT EXISTS workflow_versions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workflow_id UUID NOT NULL,
    version_number INTEGER NOT NULL,
    description VARCHAR(500),
    definition TEXT,
    published_by UUID,
    published_by_name VARCHAR(100),
    is_current BOOLEAN NOT NULL DEFAULT false,
    status VARCHAR(20) NOT NULL DEFAULT 'draft',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    node_count INTEGER,
    notes TEXT
);

-- 创建索引
CREATE INDEX IF NOT EXISTS idx_workflow_versions_workflow_id ON workflow_versions(workflow_id);
CREATE INDEX IF NOT EXISTS idx_workflow_versions_version_number ON workflow_versions(workflow_id, version_number);

-- 添加外键约束
ALTER TABLE workflow_versions 
ADD CONSTRAINT IF NOT EXISTS fk_workflow_versions_workflow 
FOREIGN KEY (workflow_id) REFERENCES workflows(id) ON DELETE CASCADE;

-- 添加注释
COMMENT ON TABLE workflow_versions IS '工作流版本表';
COMMENT ON COLUMN workflow_versions.id IS '版本ID';
COMMENT ON COLUMN workflow_versions.workflow_id IS '关联的工作流ID';
COMMENT ON COLUMN workflow_versions.version_number IS '版本号（从1开始递增）';
COMMENT ON COLUMN workflow_versions.description IS '版本描述';
COMMENT ON COLUMN workflow_versions.definition IS '工作流定义（JSON格式）';
COMMENT ON COLUMN workflow_versions.published_by IS '发布人ID';
COMMENT ON COLUMN workflow_versions.published_by_name IS '发布人名称';
COMMENT ON COLUMN workflow_versions.is_current IS '是否是当前版本';
COMMENT ON COLUMN workflow_versions.status IS '状态：draft-草稿, published-已发布, archived-已归档';
COMMENT ON COLUMN workflow_versions.created_at IS '创建时间';
COMMENT ON COLUMN workflow_versions.updated_at IS '更新时间';
COMMENT ON COLUMN workflow_versions.node_count IS '节点数量';
COMMENT ON COLUMN workflow_versions.notes IS '备注信息';

-- 创建触发器自动更新 updated_at 字段
CREATE OR REPLACE FUNCTION update_workflow_versions_updated_at()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trigger_update_workflow_versions_updated_at
BEFORE UPDATE ON workflow_versions
FOR EACH ROW
EXECUTE FUNCTION update_workflow_versions_updated_at();