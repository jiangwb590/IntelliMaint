-- 修复 document_chunks 表的 embedding 字段类型
-- 将 varchar(4000) 改为 text 类型

-- 先删除可能存在的旧数据（如果需要）
-- TRUNCATE TABLE document_chunks;

-- 修改 embedding 字段类型为 text
ALTER TABLE document_chunks ALTER COLUMN embedding TYPE text;

-- 验证修改
-- \d document_chunks
