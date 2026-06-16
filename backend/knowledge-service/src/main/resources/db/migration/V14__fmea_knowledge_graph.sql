-- V14: FMEA故障模式库 + 设备知识图谱 + 维护记录标准化
-- 创建FMEA故障模式表
CREATE TABLE IF NOT EXISTS fault_modes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id UUID NOT NULL,
    code VARCHAR(50),
    name VARCHAR(255) NOT NULL,
    equipment_type VARCHAR(100),
    component VARCHAR(200),
    failure_mechanism TEXT,
    symptom TEXT,
    severity INTEGER,
    occurrence INTEGER,
    detection INTEGER,
    rpn INTEGER,
    recommended_action TEXT,
    embedding TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_fault_modes_workspace ON fault_modes(workspace_id);
CREATE INDEX idx_fault_modes_equipment_type ON fault_modes(workspace_id, equipment_type);
CREATE INDEX idx_fault_modes_rpn ON fault_modes(workspace_id, rpn DESC);

-- 创建设备组件表
CREATE TABLE IF NOT EXISTS equipment_components (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id UUID NOT NULL,
    equipment_id UUID NOT NULL,
    name VARCHAR(255) NOT NULL,
    component_code VARCHAR(50),
    category VARCHAR(100),
    specifications TEXT,
    lifecycle_hours INTEGER,
    criticality_level VARCHAR(20),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_equipment_components_equipment ON equipment_components(equipment_id);
CREATE INDEX idx_equipment_components_workspace ON equipment_components(workspace_id, category);

-- 创建组件-故障模式关联表
CREATE TABLE IF NOT EXISTS component_fault_relations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    component_id UUID NOT NULL,
    fault_mode_id UUID NOT NULL,
    probability_weight DOUBLE PRECISION,
    notes VARCHAR(500)
);

CREATE INDEX idx_cfr_component ON component_fault_relations(component_id);
CREATE INDEX idx_cfr_fault_mode ON component_fault_relations(fault_mode_id);

-- 标准化维护记录表（如果已存在则添加缺失字段）
CREATE TABLE IF NOT EXISTS maintenance_records (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id UUID NOT NULL,
    equipment_id UUID NOT NULL,
    title VARCHAR(255),
    maintenance_type VARCHAR(50),
    description TEXT,
    replaced_components TEXT,
    parts_used VARCHAR(500),
    technician VARCHAR(100),
    result VARCHAR(200),
    status VARCHAR(50),
    cost DECIMAL(12,2),
    duration_hours DOUBLE PRECISION,
    maintenance_date TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_maintenance_records_equipment ON maintenance_records(equipment_id);
CREATE INDEX idx_maintenance_records_workspace ON maintenance_records(workspace_id, equipment_id);

-- 为fault_modes表添加向量索引支持（需要pgvector扩展）
-- 注意：需要先确保pgvector扩展已启用
-- CREATE EXTENSION IF NOT EXISTS vector;
-- 如果embedding列需要向量索引，可执行：
-- ALTER TABLE fault_modes ADD COLUMN embedding_vector vector(1536);
-- CREATE INDEX idx_fault_modes_vector ON fault_modes USING ivfflat (embedding_vector vector_cosine_ops) WITH (lists = 100);
