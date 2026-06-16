CREATE TABLE auto_case_rules (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id UUID NOT NULL,
    rule_name VARCHAR(100) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT true,
    alarm_type VARCHAR(50),
    severity VARCHAR(20),
    keywords VARCHAR(500),
    priority VARCHAR(20),
    description VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_auto_case_rules_workspace ON auto_case_rules(workspace_id);
CREATE INDEX idx_auto_case_rules_enabled ON auto_case_rules(workspace_id, enabled);
