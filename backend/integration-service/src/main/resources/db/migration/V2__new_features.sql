-- ============================================================
-- DDL: 新功能表结构 (报表引擎 / 边缘计算 / 合规审计)
-- 数据库: dianer_llmops (integration-service)
-- ============================================================

-- ==================== 报表引擎 ====================

CREATE TABLE IF NOT EXISTS report_template (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL,
    name VARCHAR(200) NOT NULL,
    template_code VARCHAR(50) NOT NULL UNIQUE,
    category VARCHAR(30),
    description TEXT,
    data_source VARCHAR(50),
    parameters_schema JSONB,
    layout_config JSONB,
    format VARCHAR(10),
    is_system BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_report_template_workspace ON report_template(workspace_id);
CREATE INDEX IF NOT EXISTS idx_report_template_category ON report_template(workspace_id, category);

CREATE TABLE IF NOT EXISTS report_instance (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL,
    template_id UUID NOT NULL REFERENCES report_template(id),
    title VARCHAR(300) NOT NULL,
    parameters JSONB,
    status VARCHAR(20),
    format VARCHAR(10),
    file_url VARCHAR(500),
    file_size BIGINT,
    generated_by UUID,
    generated_by_name VARCHAR(100),
    generation_time_ms INTEGER,
    error_message TEXT,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_report_instance_workspace ON report_instance(workspace_id);
CREATE INDEX IF NOT EXISTS idx_report_instance_template ON report_instance(workspace_id, template_id);
CREATE INDEX IF NOT EXISTS idx_report_instance_status ON report_instance(workspace_id, status);

CREATE TABLE IF NOT EXISTS report_schedule (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL,
    template_id UUID NOT NULL REFERENCES report_template(id),
    name VARCHAR(200) NOT NULL,
    cron_expression VARCHAR(100),
    parameters JSONB,
    recipients JSONB,
    format VARCHAR(10),
    enabled BOOLEAN DEFAULT TRUE,
    last_run_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_report_schedule_workspace ON report_schedule(workspace_id);

-- ==================== 边缘计算 ====================

CREATE TABLE IF NOT EXISTS edge_device (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL,
    name VARCHAR(200) NOT NULL,
    device_code VARCHAR(50) NOT NULL UNIQUE,
    type VARCHAR(30),
    status VARCHAR(30) DEFAULT 'OFFLINE',
    ip_address VARCHAR(45),
    mac_address VARCHAR(17),
    protocol VARCHAR(50),
    firmware_version VARCHAR(50),
    config_data JSONB,
    last_heartbeat_at TIMESTAMP,
    location VARCHAR(200),
    description TEXT,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_edge_device_workspace ON edge_device(workspace_id);
CREATE INDEX IF NOT EXISTS idx_edge_device_status ON edge_device(workspace_id, status);

CREATE TABLE IF NOT EXISTS edge_data_stream (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL,
    device_id UUID NOT NULL REFERENCES edge_device(id),
    name VARCHAR(200) NOT NULL,
    stream_code VARCHAR(50) NOT NULL,
    data_type VARCHAR(30),
    unit_of_measure VARCHAR(20),
    sampling_interval_ms INTEGER DEFAULT 1000,
    alert_rules JSONB,
    is_enabled BOOLEAN DEFAULT TRUE,
    last_value DOUBLE PRECISION,
    last_value_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_edge_stream_device ON edge_data_stream(device_id);
CREATE INDEX IF NOT EXISTS idx_edge_stream_workspace ON edge_data_stream(workspace_id, device_id);

CREATE TABLE IF NOT EXISTS edge_command (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL,
    device_id UUID NOT NULL REFERENCES edge_device(id),
    name VARCHAR(200) NOT NULL,
    command_type VARCHAR(30) NOT NULL,
    payload JSONB,
    status VARCHAR(20) DEFAULT 'PENDING',
    sent_by UUID,
    sent_by_name VARCHAR(100),
    sent_at TIMESTAMP,
    acknowledged_at TIMESTAMP,
    completed_at TIMESTAMP,
    result_data JSONB,
    error_message TEXT,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_edge_command_workspace ON edge_command(workspace_id);
CREATE INDEX IF NOT EXISTS idx_edge_command_device ON edge_command(workspace_id, device_id);
CREATE INDEX IF NOT EXISTS idx_edge_command_status ON edge_command(workspace_id, status);

-- ==================== 合规审计 ====================

CREATE TABLE IF NOT EXISTS compliance_clause (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL,
    clause_number VARCHAR(20) NOT NULL,
    title VARCHAR(500) NOT NULL,
    description TEXT,
    category VARCHAR(30),
    is_required BOOLEAN DEFAULT TRUE,
    max_score INTEGER DEFAULT 100,
    sort_order INTEGER,
    created_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_compliance_clause_workspace ON compliance_clause(workspace_id);
CREATE INDEX IF NOT EXISTS idx_compliance_clause_category ON compliance_clause(workspace_id, category);

CREATE TABLE IF NOT EXISTS compliance_audit (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL,
    audit_name VARCHAR(300) NOT NULL,
    status VARCHAR(30) DEFAULT 'PLANNED',
    audit_date TIMESTAMP,
    auditor_id UUID,
    auditor_name VARCHAR(100),
    overall_score INTEGER,
    total_clauses INTEGER,
    compliant_clauses INTEGER,
    non_compliant_clauses INTEGER,
    partial_clauses INTEGER,
    not_assessed_clauses INTEGER,
    summary TEXT,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_compliance_audit_workspace ON compliance_audit(workspace_id);
CREATE INDEX IF NOT EXISTS idx_compliance_audit_status ON compliance_audit(workspace_id, status);

CREATE TABLE IF NOT EXISTS compliance_assessment (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL,
    audit_id UUID NOT NULL REFERENCES compliance_audit(id),
    clause_id UUID NOT NULL REFERENCES compliance_clause(id),
    result VARCHAR(20) DEFAULT 'NOT_ASSESSED',
    score INTEGER,
    evidence TEXT,
    gap TEXT,
    improvement_action TEXT,
    assessed_by UUID,
    assessed_by_name VARCHAR(100),
    assessed_at TIMESTAMP,
    attachments JSONB,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_compliance_assessment_audit ON compliance_assessment(audit_id);
CREATE INDEX IF NOT EXISTS idx_compliance_assessment_result ON compliance_assessment(audit_id, result);
