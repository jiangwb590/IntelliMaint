-- ============================================================
-- DDL: 多租户表结构 (auth-service)
-- 数据库: dianer_llmops
-- ============================================================

-- 租户表
CREATE TABLE IF NOT EXISTS tenants (
    id UUID PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    tenant_code VARCHAR(50) NOT NULL UNIQUE,
    parent_id UUID REFERENCES tenants(id),
    tier VARCHAR(30),
    status VARCHAR(30) DEFAULT 'ACTIVE',
    contact_name VARCHAR(100),
    contact_email VARCHAR(200),
    contact_phone VARCHAR(30),
    industry VARCHAR(100),
    address VARCHAR(500),
    settings JSONB,
    license_key VARCHAR(200),
    license_expires_at TIMESTAMP,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    created_by VARCHAR(255),
    updated_by VARCHAR(255)
);

CREATE INDEX IF NOT EXISTS idx_tenants_parent ON tenants(parent_id);
CREATE INDEX IF NOT EXISTS idx_tenants_tier ON tenants(tier);

-- 租户配额表
CREATE TABLE IF NOT EXISTS tenant_quotas (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants(id),
    max_workspaces INTEGER,
    max_users INTEGER,
    max_equipment INTEGER,
    max_storage_mb INTEGER,
    max_api_calls_per_day INTEGER,
    current_workspaces INTEGER,
    current_users INTEGER,
    current_equipment INTEGER,
    current_storage_mb INTEGER,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    created_by VARCHAR(255),
    updated_by VARCHAR(255)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_tenant_quotas_tenant ON tenant_quotas(tenant_id);

-- 给workspaces表添加tenant_id列
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'workspaces' AND column_name = 'tenant_id'
    ) THEN
        ALTER TABLE workspaces ADD COLUMN tenant_id UUID REFERENCES tenants(id);
    END IF;
END $$;
