package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.DocumentChunk;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 文档片段仓库
 */
@Repository
public interface DocumentChunkRepository extends JpaRepository<DocumentChunk, UUID> {

    List<DocumentChunk> findByDocumentId(UUID documentId);

    List<DocumentChunk> findByDocumentIdOrderByChunkIndex(UUID documentId);

    List<DocumentChunk> findByKnowledgeBaseId(UUID knowledgeBaseId);

    /**
     * 分页查询文档分片
     */
    Page<DocumentChunk> findByDocumentIdOrderByChunkIndexAsc(UUID documentId, Pageable pageable);

    /**
     * 根据文档ID和分片ID查询
     */
    Optional<DocumentChunk> findByIdAndDocumentId(UUID id, UUID documentId);

    /**
     * 统计文档的分片数量
     */
    long countByDocumentId(UUID documentId);

    void deleteByDocumentId(UUID documentId);

    void deleteByKnowledgeBaseId(UUID knowledgeBaseId);

    long countByKnowledgeBaseId(UUID knowledgeBaseId);

    /**
     * 向量相似度搜索 (使用pgvector的<=>操作符计算余弦距离)
     * 注意：<=> 返回的是距离（越小越相似），所以使用 ASC 排序
     * 余弦距离范围是 0-2，阈值 1.0 相当于余弦相似度 > 0.5
     */
    @Query(value = "SELECT * FROM document_chunks " +
            "WHERE knowledge_base_id = :knowledgeBaseId " +
            "AND embedding IS NOT NULL " +
            "AND cast(embedding as vector) <=> cast(:embedding as vector) < 1.0 " +
            "ORDER BY cast(embedding as vector) <=> cast(:embedding as vector) ASC " +
            "LIMIT :limit",
            nativeQuery = true)
    List<DocumentChunk> findSimilarByVector(
            @Param("knowledgeBaseId") UUID knowledgeBaseId,
            @Param("embedding") String embedding,
            @Param("limit") int limit
    );

    /**
     * 全文检索 (使用PostgreSQL的to_tsvector)
     * 使用 'simple' 配置，支持基本的中文分词
     * 同时匹配关键词在content中的位置
     */
    @Query(value = "SELECT * FROM document_chunks " +
            "WHERE knowledge_base_id = :knowledgeBaseId " +
            "AND (to_tsvector('simple', content) @@ plainto_tsquery('simple', :query) " +
            "OR content ILIKE '%' || :query || '%') " +
            "ORDER BY CASE WHEN content ILIKE '%' || :query || '%' THEN 1 ELSE 0 END DESC, " +
            "ts_rank_cd(to_tsvector('simple', content), plainto_tsquery('simple', :query)) DESC " +
            "LIMIT :limit",
            nativeQuery = true)
    List<DocumentChunk> findByFullTextSearch(
            @Param("knowledgeBaseId") UUID knowledgeBaseId,
            @Param("query") String query,
            @Param("limit") int limit
    );

    /**
     * 混合检索: 向量相似度 + 全文检索（简化版，避免CTE列映射问题）
     * 先分别获取向量和文本检索结果，然后在Java中合并
     * 余弦距离范围是 0-2，阈值 1.0 相当于余弦相似度 > 0.5
     */
    @Query(value = "SELECT * FROM document_chunks " +
            "WHERE knowledge_base_id = :knowledgeBaseId " +
            "AND embedding IS NOT NULL " +
            "AND cast(embedding as vector) <=> cast(:embedding as vector) < 1.0 " +
            "ORDER BY cast(embedding as vector) <=> cast(:embedding as vector) ASC " +
            "LIMIT :limit",
            nativeQuery = true)
    List<DocumentChunk> findByHybridSearchVector(
            @Param("knowledgeBaseId") UUID knowledgeBaseId,
            @Param("embedding") String embedding,
            @Param("limit") int limit
    );

    /**
     * 混合检索: 全文检索部分
     */
    @Query(value = "SELECT * FROM document_chunks " +
            "WHERE knowledge_base_id = :knowledgeBaseId " +
            "AND (to_tsvector('simple', content) @@ plainto_tsquery('simple', :query) " +
            "OR content ILIKE '%' || :query || '%') " +
            "ORDER BY CASE WHEN content ILIKE '%' || :query || '%' THEN 1 ELSE 0 END DESC, " +
            "ts_rank_cd(to_tsvector('simple', content), plainto_tsquery('simple', :query)) DESC " +
            "LIMIT :limit",
            nativeQuery = true)
    List<DocumentChunk> findByHybridSearchText(
            @Param("knowledgeBaseId") UUID knowledgeBaseId,
            @Param("query") String query,
            @Param("limit") int limit
    );
}
