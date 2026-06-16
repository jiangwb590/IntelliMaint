package com.llmops.knowledge.consumer;

import com.llmops.knowledge.entity.Document;
import com.llmops.knowledge.entity.DocumentChunk;
import com.llmops.knowledge.processor.TextChunker;
import com.llmops.knowledge.repository.DocumentChunkRepository;
import com.llmops.knowledge.repository.DocumentRepository;
import com.llmops.knowledge.repository.KnowledgeBaseRepository;
import com.llmops.knowledge.service.DashScopeEmbeddingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.ConsumeMode;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 文档向量化消费者
 * 顺序消费，保证文档片段顺序
 */
@Slf4j
//@Service  // disabled: RocketMQ consumer
@ConditionalOnProperty(name = "rocketmq.consumer.enabled", havingValue = "true", matchIfMissing = true)
/*@RocketMQMessageListener(...) disabled for local dev*/
@RequiredArgsConstructor
public class DocumentEmbeddingConsumer implements RocketMQListener<DocumentEmbeddingMessage> {

    private final DocumentRepository documentRepository;
    private final DocumentChunkRepository chunkRepository;
    private final KnowledgeBaseRepository knowledgeBaseRepository;
    private final DashScopeEmbeddingService dashScopeEmbeddingService;
    private final TextChunker textChunker;

    @Override
    @Transactional
    public void onMessage(DocumentEmbeddingMessage message) {
        log.info("接收到文档向量化消息: documentId={}, knowledgeBaseId={}",
                message.getDocumentId(), message.getKnowledgeBaseId());

        try {
            // 1. 获取文档
            Document document = documentRepository.findById(message.getDocumentId())
                    .orElseThrow(() -> new RuntimeException("文档不存在: " + message.getDocumentId()));

            // 2. 更新文档状态为处理中
            document.setStatus("processing");
            documentRepository.save(document);

            // 3. 删除旧的向量（如果有）
            chunkRepository.deleteByDocumentId(document.getId());

            // 4. 文本分块（根据配置参数）
            String content = document.getContent();
            if (content == null || content.isEmpty()) {
                throw new RuntimeException("文档内容为空");
            }

            // 根据segmentMode选择分块策略
            List<String> chunks;
            if ("custom".equals(message.getSegmentMode()) && message.getSeparator() != null) {
                // 自定义分段
                chunks = textChunker.chunkBySeparator(content, message.getSeparator(), message.getMaxLength());
            } else {
                // 自动分段（语义分段）
                int chunkSize = message.getChunkSize() != null ? message.getChunkSize() : 1000;
                int chunkOverlap = message.getChunkOverlap() != null ? message.getChunkOverlap() : 200;
                chunks = textChunker.chunkRecursive(content, chunkSize, chunkOverlap);
            }
            log.info("文档分块完成: 共{}个片段, mode={}", chunks.size(), message.getSegmentMode());

            // 5. 批量向量化
            List<DocumentChunk> documentChunks = new ArrayList<>();
            int batchSize = 10; // 每批处理10个片段

            for (int i = 0; i < chunks.size(); i += batchSize) {
                List<String> batch = chunks.subList(i, Math.min(i + batchSize, chunks.size()));

                // 调用DashScope进行向量化
                List<List<Float>> embeddings = dashScopeEmbeddingService.embedTexts(batch);

                // 6. 创建DocumentChunk实体
                for (int j = 0; j < batch.size(); j++) {
                    String chunkContent = batch.get(j);
                    DocumentChunk chunk = new DocumentChunk();
                    chunk.setId(UUID.randomUUID());
                    chunk.setDocumentId(document.getId());
                    chunk.setKnowledgeBaseId(message.getKnowledgeBaseId());
                    chunk.setContent(chunkContent);
                    chunk.setChunkIndex(i + j);
                    chunk.setCharCount(chunkContent.length());

                    // 提取关键词（每段提取5个关键词）
                    List<String> keywords = textChunker.extractKeywords(chunkContent, 5);
                    chunk.setKeywords(keywords);

                    // 转换embedding为pgvector字符串格式存储
                    if (j < embeddings.size()) {
                        List<Float> embeddingList = embeddings.get(j);
                        StringBuilder sb = new StringBuilder("[");
                        for (int k = 0; k < embeddingList.size(); k++) {
                            if (k > 0) sb.append(",");
                            sb.append(embeddingList.get(k));
                        }
                        sb.append("]");
                        chunk.setEmbedding(sb.toString());
                    }

                    chunk.setEnabled(true);
                    chunk.setCreatedAt(LocalDateTime.now());
                    chunk.setUpdatedAt(LocalDateTime.now());

                    documentChunks.add(chunk);
                }
            }

            // 7. 批量保存向量
            chunkRepository.saveAll(documentChunks);

            // 8. 更新文档状态为已完成，并统计字符数和分片数
            document.setStatus("completed");
            document.setProcessedAt(LocalDateTime.now());
            document.setCharCount(content.length());
            document.setChunkCount(documentChunks.size());
            documentRepository.save(document);

            // 9. 更新知识库统计
            updateKnowledgeBaseStats(message.getKnowledgeBaseId());

            log.info("文档向量化完成: documentId={}, 共{}个向量片段",
                    message.getDocumentId(), documentChunks.size());

        } catch (Exception e) {
            log.error("文档向量化失败: documentId={}", message.getDocumentId(), e);

            // 更新文档状态为失败
            Document document = documentRepository.findById(message.getDocumentId()).orElse(null);
            if (document != null) {
                document.setStatus("failed");
                document.setErrorMessage(e.getMessage());
                documentRepository.save(document);
            }

            // 抛出异常，让RocketMQ重试
            throw new RuntimeException("文档向量化失败", e);
        }
    }

    /**
     * 更新知识库统计信息
     */
    private void updateKnowledgeBaseStats(UUID knowledgeBaseId) {
        var kb = knowledgeBaseRepository.findById(knowledgeBaseId).orElse(null);
        if (kb != null) {
            long docCount = documentRepository.countByKnowledgeBaseIdAndStatus(knowledgeBaseId, "completed");
            long chunkCount = chunkRepository.countByKnowledgeBaseId(knowledgeBaseId);

            kb.setDocumentCount((int) docCount);
            kb.setChunkCount((int) chunkCount);
            knowledgeBaseRepository.save(kb);
        }
    }

}
