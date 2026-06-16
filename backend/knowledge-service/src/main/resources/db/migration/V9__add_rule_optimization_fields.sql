ALTER TABLE auto_case_rules ADD COLUMN weight INTEGER DEFAULT 100;
ALTER TABLE auto_case_rules ADD COLUMN trigger_count BIGINT DEFAULT 0;
ALTER TABLE auto_case_rules ADD COLUMN success_count BIGINT DEFAULT 0;
