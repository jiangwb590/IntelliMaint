-- V11: 预测性维护阈值配置表
CREATE TABLE IF NOT EXISTS prediction_threshold_config (
    id                              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id                    UUID        NOT NULL,
    equipment_type                  VARCHAR(100) NOT NULL DEFAULT 'DEFAULT',

    -- 风险等级边界
    risk_critical_threshold         DECIMAL(5,2),
    risk_high_threshold             DECIMAL(5,2),
    risk_medium_threshold           DECIMAL(5,2),
    fault_weight                    DECIMAL(3,2),
    anomaly_weight                  DECIMAL(3,2),

    -- 规则引擎评分
    near_threshold_score            DECIMAL(5,2),
    rising_trend_score              DECIMAL(5,2),
    distance_ratio_threshold        DECIMAL(3,2),
    distance_ratio_score            DECIMAL(5,2),
    over_limit_score                DECIMAL(5,2),

    -- 历史与健康因素
    hist_fault_count_threshold      INTEGER,
    hist_fault_score                DECIMAL(5,2),
    recent_fault_multiplier         DECIMAL(3,2),
    health_score_threshold          DECIMAL(5,2),
    health_score_penalty_multiplier DECIMAL(3,2),

    -- 故障类型推断 & 剩余寿命
    vibration_fault_threshold       DECIMAL(5,2),
    temperature_fault_threshold     DECIMAL(5,2),
    current_fault_threshold         DECIMAL(5,2),
    fault_type_prob_threshold       DECIMAL(5,2),
    base_lifetime_hours             INTEGER,

    -- 异常检测
    zscore_high_threshold           DECIMAL(3,2),
    zscore_high_score               DECIMAL(5,2),
    zscore_medium_threshold         DECIMAL(3,2),
    zscore_medium_score             DECIMAL(5,2),
    near_threshold_anomaly_score    DECIMAL(5,2),

    -- 特征工程
    near_threshold_ratio            DECIMAL(3,2),
    trend_rising_threshold          DECIMAL(5,4),
    trend_falling_threshold         DECIMAL(5,4),
    feature_lookback_hours          INTEGER,

    description                     TEXT,
    updated_at                      TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_prediction_threshold_workspace_type UNIQUE (workspace_id, equipment_type)
);

COMMENT ON TABLE  prediction_threshold_config IS '预测性维护阈值配置（NULL值表示使用硬编码默认值）';

CREATE INDEX IF NOT EXISTS idx_prediction_threshold_workspace
    ON prediction_threshold_config (workspace_id);

-- 插入 DEFAULT 种子数据（NULL = 使用代码中的硬编码默认值）
INSERT INTO prediction_threshold_config (workspace_id, equipment_type, updated_at)
VALUES ('4425f619-0708-4616-8a3a-5a60eaf708f3', 'DEFAULT', CURRENT_TIMESTAMP);
