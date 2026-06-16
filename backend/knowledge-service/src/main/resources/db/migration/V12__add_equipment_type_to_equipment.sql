-- 为设备表添加设备类型字段
ALTER TABLE equipment ADD COLUMN IF NOT EXISTS equipment_type VARCHAR(100);

-- 根据设备名称关键词回填已有数据的设备类型
UPDATE equipment SET equipment_type = 'pump'       WHERE equipment_type IS NULL AND LOWER(name) LIKE '%泵%';
UPDATE equipment SET equipment_type = 'compressor'  WHERE equipment_type IS NULL AND (LOWER(name) LIKE '%压缩%' OR LOWER(name) LIKE '%空压%');
UPDATE equipment SET equipment_type = 'motor'       WHERE equipment_type IS NULL AND (LOWER(name) LIKE '%电机%' OR LOWER(name) LIKE '%马达%');
UPDATE equipment SET equipment_type = 'gearbox'     WHERE equipment_type IS NULL AND LOWER(name) LIKE '%减速%';
UPDATE equipment SET equipment_type = 'cnc'         WHERE equipment_type IS NULL AND (LOWER(name) LIKE '%数控%' OR LOWER(name) LIKE '%加工中心%' OR LOWER(name) LIKE '%CNC%');
UPDATE equipment SET equipment_type = 'conveyor'    WHERE equipment_type IS NULL AND LOWER(name) LIKE '%输送%';
UPDATE equipment SET equipment_type = 'robot'       WHERE equipment_type IS NULL AND (LOWER(name) LIKE '%机器人%' OR LOWER(name) LIKE '%机械臂%');
UPDATE equipment SET equipment_type = 'welder'      WHERE equipment_type IS NULL AND LOWER(name) LIKE '%焊%';
-- 未匹配的设备默认为 DEFAULT
UPDATE equipment SET equipment_type = 'DEFAULT'     WHERE equipment_type IS NULL;
