-- 修复 document_chunks 表的 embedding 字段，改为 pgvector vector 类型
-- 注意：执行此脚本会删除现有的分片数据，需要重新上传文档

-- 1. 首先启用 pgvector 扩展（如果还没有启用）
CREATE EXTENSION IF NOT EXISTS "vector";

-- 2. 删除旧表（因为修改字段类型需要重新创建表）
DROP TABLE IF EXISTS document_chunks;

-- 3. 重新创建 document_chunks 表，使用正确的字段类型
CREATE TABLE document_chunks (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    document_id UUID NOT NULL,
    knowledge_base_id UUID NOT NULL,
    content TEXT NOT NULL,
    char_count INTEGER,
    token_count INTEGER,
    keywords JSONB,
    embedding VECTOR(1536),  -- 使用 pgvector 的 vector 类型，维度为 1536
    chunk_index INTEGER,
    metadata JSONB DEFAULT '{}',
    enabled BOOLEAN DEFAULT true,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 4. 创建索引
CREATE INDEX idx_document_chunks_document_id ON document_chunks(document_id);
CREATE INDEX idx_document_chunks_knowledge_base_id ON document_chunks(knowledge_base_id);

-- 5. 创建向量相似度搜索索引（使用 HNSW 算法）
CREATE INDEX idx_document_chunks_embedding ON document_chunks 
USING hnsw (embedding vector_cosine_ops);

-- 6. 添加外键约束（可选）
-- ALTER TABLE document_chunks 
-- ADD CONSTRAINT fk_document_chunks_document 
-- FOREIGN KEY (document_id) REFERENCES documents(id) ON DELETE CASCADE;

-- 验证表结构
-- \d document_chunks

-- 说明：
-- - VECTOR(1536) 是 pgvector 扩展提供的类型，用于存储 1536 维的向量
-- - text-embedding-v2 模型输出的向量维度就是 1536
-- - HNSW 索引用于加速向量相似度搜索
-- - 执行此脚本后，需要重新上传文档才能生成分片和向量
