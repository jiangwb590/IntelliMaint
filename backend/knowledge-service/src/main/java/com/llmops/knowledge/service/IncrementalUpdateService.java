package com.llmops.knowledge.service;

import com.llmops.common.exception.BusinessException;
import com.llmops.knowledge.dto.DocumentProcessConfig;
import com.llmops.knowledge.dto.IncrementalUpdateResultDTO;
import com.llmops.knowledge.entity.Document;
import com.llmops.knowledge.entity.DocumentChunk;
import com.llmops.knowledge.processor.TextChunker;
import com.llmops.knowledge.repository.DocumentChunkRepository;
import com.llmops.knowledge.repository.DocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 知识库增量更新服务
 * 通过内容哈希检测变化，只更新变化的部分
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IncrementalUpdateService {

    private final DocumentRepository documentRepository;
    private final DocumentChunkRepository chunkRepository;
    private final DashScopeEmbeddingService dashScopeEmbeddingService;
    private final TextChunker textChunker;

    /**
     * 计算内容哈希
     */
    public String calculateContentHash(String content) {
        if (content == null || content.isEmpty()) {
            return null;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            log.error("计算内容哈希失败", e);
            return null;
        }
    }

    /**
     * 检查文档是否需要更新
     * @return true 表示需要更新，false 表示内容未变化
     */
    public boolean needsUpdate(Document document, String newContent) {
        if (document == null) {
            return true;
        }
        String newHash = calculateContentHash(newContent);
        String oldHash = document.getContentHash();
        
        if (oldHash == null || newHash == null) {
            return true;
        }
        
        return !oldHash.equals(newHash);
    }

    /**
     * 增量更新文档
     * 只更新变化的分块，保留未变化的分块
     */
    @Transactional
    public IncrementalUpdateResultDTO incrementalUpdate(
            UUID documentId, 
            UUID knowledgeBaseId, 
            String newContent,
            DocumentProcessConfig config) {
        
        log.info("开始增量更新文档: documentId={}", documentId);
        
        IncrementalUpdateResultDTO result = IncrementalUpdateResultDTO.builder()
                .documentId(documentId)
                .build();
        
        // 获取文档
        Document document = documentRepository.findById(documentId)
                .orElseThrow(() -> new BusinessException("文档不存在: " + documentId));
        
        // 计算新内容哈希
        String newContentHash = calculateContentHash(newContent);
        
        // 检查是否需要更新
        if (!needsUpdate(document, newContent)) {
            log.info("文档内容未变化，跳过更新: documentId={}", documentId);
            result.setSkipped(true);
            result.setMessage("文档内容未变化");
            return result;
        }
        
        // 更新文档状态
        document.setStatus("processing");
        documentRepository.save(document);
        
        try {
            // 分块
            List<String> newChunks = chunkContent(newContent, config);
            
            // 获取现有分块
            List<DocumentChunk> existingChunks = chunkRepository.findByDocumentIdOrderByChunkIndex(documentId);
            Map<String, DocumentChunk> existingChunkMap = new HashMap<>();
            for (DocumentChunk chunk : existingChunks) {
                if (chunk.getContentHash() != null) {
                    existingChunkMap.put(chunk.getContentHash(), chunk);
                }
            }
            
            // 处理新分块
            List<DocumentChunk> chunksToSave = new ArrayList<>();
            List<DocumentChunk> chunksToDelete = new ArrayList<>();
            Set<String> matchedHashes = new HashSet<>();
            
            for (int i = 0; i < newChunks.size(); i++) {
                String chunkContent = newChunks.get(i);
                String chunkHash = calculateContentHash(chunkContent);
                
                // 检查是否已存在相同的分块
                DocumentChunk existingChunk = existingChunkMap.get(chunkHash);
                
                if (existingChunk != null) {
                    // 分块内容相同，复用
                    matchedHashes.add(chunkHash);
                    existingChunk.setChunkIndex(i);
                    existingChunk.setUpdatedAt(LocalDateTime.now());
                    chunksToSave.add(existingChunk);
                    result.setReusedCount(result.getReusedCount() + 1);
                } else {
                    // 新分块，需要向量化
                    DocumentChunk newChunk = createNewChunk(documentId, knowledgeBaseId, chunkContent, chunkHash, i);
                    chunksToSave.add(newChunk);
                    result.setCreatedCount(result.getCreatedCount() + 1);
                }
            }
            
            // 找出需要删除的分块
            for (DocumentChunk chunk : existingChunks) {
                if (!matchedHashes.contains(chunk.getContentHash())) {
                    chunksToDelete.add(chunk);
                }
            }
            
            // 删除旧分块
            if (!chunksToDelete.isEmpty()) {
                chunkRepository.deleteAll(chunksToDelete);
                result.setDeletedCount(chunksToDelete.size());
            }
            
            // 保存新分块和更新的分块
            chunkRepository.saveAll(chunksToSave);
            
            // 更新文档
            document.setContent(newContent);
            document.setContentHash(newContentHash);
            document.setChunkCount(newChunks.size());
            document.setCharCount(newContent.length());
            document.setStatus("completed");
            document.setProcessedAt(LocalDateTime.now());
            documentRepository.save(document);
            
            result.setSuccess(true);
            result.setMessage(String.format("增量更新完成: 复用%d, 新增%d, 删除%d", 
                    result.getReusedCount(), result.getCreatedCount(), result.getDeletedCount()));
            
            log.info("文档增量更新完成: documentId={}, reused={}, created={}, deleted={}", 
                    documentId, result.getReusedCount(), result.getCreatedCount(), result.getDeletedCount());
            
        } catch (Exception e) {
            log.error("文档增量更新失败: documentId={}", documentId, e);
            document.setStatus("failed");
            document.setErrorMessage(e.getMessage());
            documentRepository.save(document);
            result.setSuccess(false);
            result.setMessage("更新失败: " + e.getMessage());
        }
        
        return result;
    }
    
    /**
     * 创建新分块
     */
    private DocumentChunk createNewChunk(UUID documentId, UUID knowledgeBaseId, 
            String content, String contentHash, int chunkIndex) {
        
        // 提取关键词
        List<String> keywords = textChunker.extractKeywords(content, 5);
        
        // 向量化
        List<Float> embeddingList = dashScopeEmbeddingService.embedText(content);
        String embedding = null;
        if (embeddingList != null && !embeddingList.isEmpty()) {
            StringBuilder sb = new StringBuilder("[");
            for (int j = 0; j < embeddingList.size(); j++) {
                if (j > 0) sb.append(",");
                sb.append(embeddingList.get(j));
            }
            sb.append("]");
            embedding = sb.toString();
        }
        
        DocumentChunk chunk = new DocumentChunk();
        chunk.setDocumentId(documentId);
        chunk.setKnowledgeBaseId(knowledgeBaseId);
        chunk.setContent(content);
        chunk.setContentHash(contentHash);
        chunk.setCharCount(content.length());
        chunk.setTokenCount(embeddingList != null ? embeddingList.size() : 0);
        chunk.setKeywords(keywords);
        chunk.setEmbedding(embedding);
        chunk.setChunkIndex(chunkIndex);
        chunk.setEnabled(true);
        chunk.setCreatedAt(LocalDateTime.now());
        chunk.setUpdatedAt(LocalDateTime.now());
        
        return chunk;
    }
    
    /**
     * 文档分块
     */
    private List<String> chunkContent(String content, DocumentProcessConfig config) {
        if (config == null) {
            config = new DocumentProcessConfig();
        }
        
        if ("custom".equals(config.getSegmentMode()) && config.getSeparator() != null) {
            int maxLength = config.getMaxLength() != null ? config.getMaxLength() : 1000;
            return textChunker.chunkBySeparator(content, config.getSeparator(), maxLength);
        } else {
            int chunkSize = config.getChunkSize() != null ? config.getChunkSize() : 1000;
            int chunkOverlap = config.getChunkOverlap() != null ? config.getChunkOverlap() : 200;
            return textChunker.chunkRecursive(content, chunkSize, chunkOverlap);
        }
    }
}
