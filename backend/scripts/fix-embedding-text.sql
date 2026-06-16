-- 修改 document_chunks 表的 embedding 字段为 text 类型
-- 这个脚本将 vector 类型改为 text 类型

-- 1. 删除旧表（因为修改字段类型需要重新创建表）
-- 注意：这会丢失所有分片数据
DROP TABLE IF EXISTS document_chunks;

-- 2. 重新创建 document_chunks 表，使用 text 类型存储向量
CREATE TABLE document_chunks (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    document_id UUID NOT NULL,
    knowledge_base_id UUID NOT NULL,
    content TEXT NOT NULL,
    char_count INTEGER,
    token_count INTEGER,
    keywords JSONB,
    embedding TEXT,  -- 使用 text 类型存储向量字符串 [x,x,x,...]
    chunk_index INTEGER,
    metadata JSONB DEFAULT '{}',
    enabled BOOLEAN DEFAULT true,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 3. 创建索引
CREATE INDEX idx_document_chunks_document_id ON document_chunks(document_id);
CREATE INDEX idx_document_chunks_knowledge_base_id ON document_chunks(knowledge_base_id);

-- 注意：
-- - 使用 text 类型存储向量，格式为 [x,x,x,...]
-- - 查询时使用 cast(embedding as vector) 转换为 vector 类型进行相似度计算
-- - 执行此脚本后，需要重新上传文档才能生成分片和向量
