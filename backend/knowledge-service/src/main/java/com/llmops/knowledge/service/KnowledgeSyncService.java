package com.llmops.knowledge.service;

import com.llmops.knowledge.entity.Document;
import com.llmops.knowledge.entity.DocumentChunk;
import com.llmops.knowledge.entity.FaultKnowledgeChunk;
import com.llmops.knowledge.repository.DocumentChunkRepository;
import com.llmops.knowledge.repository.DocumentRepository;
import com.llmops.knowledge.repository.FaultKnowledgeChunkRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * 知识同步服务 - 将通用知识库的文档同步到故障知识库
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeSyncService {

    private final DocumentChunkRepository documentChunkRepository;
    private final DocumentRepository documentRepository;
    private final FaultKnowledgeChunkRepository faultKnowledgeChunkRepository;
    private final DashScopeEmbeddingService embeddingService;

    /**
     * 同步文档到故障知识库
     * @param workspaceId 工作空间ID
     * @param documentId 文档ID
     * @param equipmentId 关联设备ID（可选）
     */
    @Transactional
    public void syncDocumentToFaultKnowledge(UUID workspaceId, UUID documentId, UUID equipmentId) {
        // 1. 获取文档信息
        Document document = documentRepository.findById(documentId)
            .orElseThrow(() -> new RuntimeException("Document not found: " + documentId));

        // 2. 获取文档的所有分块
        var chunks = documentChunkRepository.findByDocumentId(documentId);

        log.info("Syncing {} chunks from document {} to fault knowledge", chunks.size(), documentId);

        // 3. 转换并保存到故障知识库
        for (DocumentChunk chunk : chunks) {
            FaultKnowledgeChunk faultChunk = new FaultKnowledgeChunk();
            faultChunk.setWorkspaceId(workspaceId);
            faultChunk.setEquipmentId(equipmentId);
            faultChunk.setSourceType("maintenance_doc");
            faultChunk.setSourceId(documentId);
            faultChunk.setTitle(chunk.getMetadata() != null ?
                (String) chunk.getMetadata().get("title") : "维护文档");
            faultChunk.setContent(chunk.getContent());
            faultChunk.setEmbedding(chunk.getEmbedding());
            faultChunk.setEnabled(true);

            faultKnowledgeChunkRepository.save(faultChunk);
        }

        log.info("Successfully synced document {} to fault knowledge", documentId);
    }

    /**
     * 删除同步的故障知识
     */
    @Transactional
    public void removeSyncedKnowledge(UUID workspaceId, UUID documentId) {
        faultKnowledgeChunkRepository.deleteByWorkspaceIdAndSourceTypeAndSourceId(workspaceId, "maintenance_doc", documentId);
        log.info("Removed synced knowledge for document {}", documentId);
    }
}
