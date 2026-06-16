-- V13: 设备类型字典表（全局，不区分工作空间）
CREATE TABLE IF NOT EXISTS equipment_type_dict (
    id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(50) NOT NULL UNIQUE,
    label       VARCHAR(100) NOT NULL,
    description TEXT,
    sort_order  INTEGER     NOT NULL DEFAULT 0,
    is_active   BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE  equipment_type_dict IS '设备类型字典（全局，不区分工作空间）';
COMMENT ON COLUMN equipment_type_dict.code  IS '类型编码，英文唯一键，如 pump / compressor';
COMMENT ON COLUMN equipment_type_dict.label IS '显示名称，如 泵类设备 / 压缩机';
COMMENT ON COLUMN equipment_type_dict.sort_order IS '排序序号，越小越靠前';
COMMENT ON COLUMN equipment_type_dict.is_active IS '是否启用，用于下拉选项过滤';

-- 种子数据：与原前端 EQUIPMENT_TYPE_OPTIONS 硬编码一致
INSERT INTO equipment_type_dict (code, label, description, sort_order) VALUES
    ('pump',       '泵类设备',     '各类泵类设备，包含离心泵、柱塞泵等',    1),
    ('compressor', '压缩机',       '空气压缩机及气体压缩设备',             2),
    ('motor',      '电机',         '各类电动机及驱动设备',                  3),
    ('gearbox',    '减速机',       '齿轮减速机及变速传动装置',              4),
    ('cnc',        '数控机床',     'CNC加工中心及数控设备',                 5),
    ('conveyor',   '输送设备',     '传送带及物料输送系统',                  6),
    ('robot',      '机器人/机械臂', '工业机器人及协作机械臂',               7),
    ('welder',     '焊接设备',     '各类焊接设备，包含弧焊、点焊等',         8),
    ('DEFAULT',    '通用设备',     '未归入特定类型的通用设备',              99);
