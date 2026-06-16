package com.llmops.knowledge.service;

import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.Result;
import com.llmops.common.result.ResultCode;
import com.llmops.knowledge.dto.*;
import com.llmops.knowledge.entity.Document;
import com.llmops.knowledge.entity.DocumentChunk;
import com.llmops.knowledge.entity.KnowledgeBase;
import com.llmops.knowledge.feign.AIServiceClient;
import com.llmops.knowledge.processor.DocumentProcessor;
import com.llmops.knowledge.processor.TextChunker;
import com.llmops.knowledge.repository.DocumentChunkRepository;
import com.llmops.knowledge.repository.DocumentRepository;
import com.llmops.knowledge.repository.KnowledgeBaseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import com.llmops.knowledge.consumer.DocumentEmbeddingMessage;
import com.llmops.knowledge.retrieval.RerankService;

/**
 * 知识库服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeBaseService {

    private final KnowledgeBaseRepository knowledgeBaseRepository;
    private final DocumentRepository documentRepository;
    private final DocumentChunkRepository chunkRepository;
    private final DocumentProcessor documentProcessor;
    private final TextChunker textChunker;
    private final RocketMQTemplate rocketMQTemplate;
    private final AIServiceClient aiServiceClient;
    private final DashScopeEmbeddingService dashScopeEmbeddingService;
    private final CosStorageService cosStorageService;
    private final RerankService rerankService;
    private final IncrementalUpdateService incrementalUpdateService;

    /**
     * 创建知识库
     */
    @Transactional
    public KnowledgeBaseDTO createKnowledgeBase(KnowledgeBaseDTO dto, UUID userId) {
        KnowledgeBase kb = new KnowledgeBase();
        // ID 由 JPA @GeneratedValue 自动生成，不要手动设置
        kb.setWorkspaceId(dto.getWorkspaceId());
        kb.setName(dto.getName());
        kb.setNameEn(dto.getNameEn());
        kb.setDescription(dto.getDescription());
        kb.setIconUrl(dto.getIconUrl());
        kb.setEmbeddingModel(dto.getEmbeddingModel() != null ? dto.getEmbeddingModel() : "text-embedding-v2");
        kb.setStatus("active");
        kb.setSettings(dto.getSettings());
        kb.setCreatedBy(userId.toString());
        kb.setCreatedAt(LocalDateTime.now());
        kb.setUpdatedAt(LocalDateTime.now());

        kb = knowledgeBaseRepository.save(kb);
        return convertToDTO(kb);
    }

    /**
     * 更新知识库
     */
    @Transactional
    public KnowledgeBaseDTO updateKnowledgeBase(UUID id, KnowledgeBaseDTO dto) {
        KnowledgeBase kb = knowledgeBaseRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "知识库不存在"));

        if (dto.getName() != null) {
            kb.setName(dto.getName());
        }
        if (dto.getNameEn() != null) {
            kb.setNameEn(dto.getNameEn());
        }
        if (dto.getDescription() != null) {
            kb.setDescription(dto.getDescription());
        }
        if (dto.getIconUrl() != null) {
            kb.setIconUrl(dto.getIconUrl());
        }
        if (dto.getSettings() != null) {
            kb.setSettings(dto.getSettings());
        }
        kb.setUpdatedAt(LocalDateTime.now());

        kb = knowledgeBaseRepository.save(kb);
        return convertToDTO(kb);
    }

    /**
     * 删除知识库
     */
    @Transactional
    public void deleteKnowledgeBase(UUID id) {
        KnowledgeBase kb = knowledgeBaseRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "知识库不存在"));

        // 删除所有文档和向量
        chunkRepository.deleteByKnowledgeBaseId(id);
        documentRepository.deleteAll(documentRepository.findByKnowledgeBaseId(id));

        knowledgeBaseRepository.delete(kb);
    }

    /**
     * 获取知识库详情
     */
    public KnowledgeBaseDTO getKnowledgeBase(UUID id) {
        KnowledgeBase kb = knowledgeBaseRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "知识库不存在"));
        return convertToDTO(kb);
    }

    /**
     * 获取工作空间的知识库列表（分页）
     */
    public Page<KnowledgeBaseDTO> listKnowledgeBases(UUID workspaceId, Pageable pageable) {
        List<KnowledgeBase> allKbs = knowledgeBaseRepository.findByWorkspaceId(workspaceId);

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), allKbs.size());

        List<KnowledgeBaseDTO> content = allKbs.subList(start, end)
                .stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());

        return new PageImpl<>(content, pageable, allKbs.size());
    }

    /**
     * 上传文档
     */
    @Transactional
    public UploadResultDTO uploadDocument(UUID knowledgeBaseId, MultipartFile file, UUID userId, DocumentProcessConfig config) {
        if (config == null) {
            config = new DocumentProcessConfig(); // 使用默认配置
        }
        KnowledgeBase kb = knowledgeBaseRepository.findById(knowledgeBaseId)
                .orElseThrow(() -> new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "知识库不存在"));

        try {
            // 1. 上传文件到 COS
            String fileUrl = cosStorageService.uploadFile(file);
            log.info("文件已上传至 COS: {}", fileUrl);

            // 2. 提取文档内容
            String content = documentProcessor.extractContent(file);
            content = documentProcessor.cleanText(content);

            // 3. 提取元数据
            Map<String, Object> metadata = documentProcessor.extractMetadata(file);
            metadata.put("uploaderId", userId.toString());
            metadata.put("originalFilename", file.getOriginalFilename());

            // 4. 保存文档记录
            Document document = new Document();
            document.setKnowledgeBaseId(knowledgeBaseId);
            document.setFileName(file.getOriginalFilename());
            document.setFileType(file.getContentType());
            document.setFileSize(file.getSize());
            document.setFileUrl(fileUrl);  // 保存 COS 文件 URL
            document.setContent(content);
            document.setMetadata(metadata);
            document.setStatus("pending");

            document = documentRepository.save(document);

            // 4. 同步处理文档（不使用 RocketMQ）
            processDocumentSync(document.getId(), knowledgeBaseId, config);

            log.info("文档上传并处理成功: documentId={}", document.getId());

            return UploadResultDTO.builder()
                    .documentId(document.getId())
                    .fileName(file.getOriginalFilename())
                    .fileSize(file.getSize())
                    .status("completed")
                    .message("文档上传并处理成功")
                    .build();

        } catch (Exception e) {
            log.error("文档上传失败: {}", file.getOriginalFilename(), e);
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "文档处理失败: " + e.getMessage());
        }
    }

    /**
     * 获取文档列表（分页）
     */
    public Page<DocumentDTO> listDocuments(UUID knowledgeBaseId, Pageable pageable) {
        // 获取所有文档
        List<Document> allDocs = documentRepository.findByKnowledgeBaseId(knowledgeBaseId);

        // 手动分页
        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), allDocs.size());

        List<DocumentDTO> content = allDocs.subList(start, end)
                .stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());

        return new PageImpl<>(content, pageable, allDocs.size());
    }

    /**
     * 删除文档
     */
    @Transactional
    public void deleteDocument(UUID documentId) {
        Document document = documentRepository.findById(documentId)
                .orElseThrow(() -> new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "文档不存在"));

        // 删除向量
        chunkRepository.deleteByDocumentId(documentId);

        // 删除文档
        documentRepository.delete(document);

        // 更新知识库统计
        updateKnowledgeBaseStats(document.getKnowledgeBaseId());
    }

    /**
     * 搜索知识库
     */
    public List<SearchResultDTO> search(UUID knowledgeBaseId, SearchRequest request) {
        KnowledgeBase kb = knowledgeBaseRepository.findById(knowledgeBaseId)
                .orElseThrow(() -> new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "知识库不存在"));

        String searchType = request.getSearchType();
        String query = request.getQuery();
        int topK = request.getTopK() != null ? request.getTopK() : 5;
        double threshold = request.getThreshold() != null ? request.getThreshold() : 0.0;
        double vectorWeight = request.getVectorWeight() != null ? request.getVectorWeight() : 0.6;
        boolean rerankEnabled = request.getRerankEnabled() != null && request.getRerankEnabled();

        List<ChunkWithScore> results;
        if ("vector".equals(searchType)) {
            // 向量检索 - 返回带分数的结果
            results = searchByVector(knowledgeBaseId, query, topK);
        } else if ("text".equals(searchType)) {
            // 全文检索 - 返回带分数的结果
            results = searchByText(knowledgeBaseId, query, topK);
        } else {
            // 混合检索 - 使用可配置的权重
            results = searchHybridWithScore(knowledgeBaseId, query, topK, vectorWeight);
        }
        
        // 应用相似度阈值过滤
        if (threshold > 0) {
            results = results.stream()
                    .filter(cs -> cs.score >= threshold)
                    .collect(Collectors.toList());
            log.info("应用相似度阈值过滤: threshold={}, 过滤后结果数={}", threshold, results.size());
        }
        
        // 重排序（如果启用）
        if (rerankEnabled && !results.isEmpty()) {
            results = rerankResults(results, query, request.getRerankModel());
        }
        
        return results.stream()
                .map(cs -> convertToSearchResult(cs.chunk, cs.score))
                .collect(Collectors.toList());
    }

    /**
     * 批量搜索多个知识库
     * 合并多个知识库的搜索结果，按相似度排序
     */
    public List<SearchResultDTO> batchSearch(List<UUID> knowledgeBaseIds, String query, int topK) {
        if (knowledgeBaseIds == null || knowledgeBaseIds.isEmpty()) {
            return Collections.emptyList();
        }

        log.info("[批量搜索] 开始搜索 {} 个知识库, query={}, topK={}", knowledgeBaseIds.size(), query, topK);

        List<ChunkWithScore> allResults = new ArrayList<>();

        // 遍历每个知识库进行搜索
        for (UUID kbId : knowledgeBaseIds) {
            try {
                // 使用混合检索
                List<ChunkWithScore> kbResults = searchHybridWithScore(kbId, query, topK, 0.6);
                allResults.addAll(kbResults);
                log.debug("[批量搜索] 知识库 {} 找到 {} 条结果", kbId, kbResults.size());
            } catch (Exception e) {
                log.warn("[批量搜索] 知识库 {} 搜索失败: {}", kbId, e.getMessage());
            }
        }

        // 按分数排序并返回前 topK 个结果
        List<SearchResultDTO> sortedResults = allResults.stream()
                .sorted((a, b) -> Double.compare(b.score, a.score))
                .limit(topK)
                .map(cs -> convertToSearchResult(cs.chunk, cs.score))
                .collect(Collectors.toList());

        log.info("[批量搜索] 合并后共 {} 条结果，返回前 {} 条", allResults.size(), sortedResults.size());

        return sortedResults;
    }
    
    /**
     * 重排序结果
     * 使用 RerankService 进行智能重排序
     */
    private List<ChunkWithScore> rerankResults(List<ChunkWithScore> results, String query, String rerankModel) {
        if (results.isEmpty()) {
            return results;
        }
        
        log.info("重排序启用: model={}, resultsCount={}", rerankModel, results.size());

        // TODO: 实现 Rerank 功能
        // 暂时返回原始排序结果
        return results.stream()
                .sorted((a, b) -> Double.compare(b.score, a.score))
                .collect(Collectors.toList());
    }

    /**
     * 向量检索 - 返回带分数的结果
     */
    private List<ChunkWithScore> searchByVector(UUID knowledgeBaseId, String query, int topK) {
        try {
            // 1. 使用 DashScope 服务将查询文本向量化（与文档处理使用相同的服务）
            List<Float> queryEmbedding = dashScopeEmbeddingService.embedText(query);
            
            if (queryEmbedding == null || queryEmbedding.isEmpty()) {
                log.warn("查询向量化失败，返回空结果");
                return Collections.emptyList();
            }

            // 2. 转换为pgvector字符串格式
            String embeddingString = convertEmbeddingToString(queryEmbedding);
            
            if (embeddingString == null) {
                log.warn("查询向量化结果为空，返回空结果");
                return Collections.emptyList();
            }
            
            log.info("向量检索查询: knowledgeBaseId={}, query={}, vectorDimension={}", 
                knowledgeBaseId, query, queryEmbedding.size());
            log.info("向量检索查询: knowledgeBaseId={}, query={}, vectorDimension={}, vectorPreview={}", 
                knowledgeBaseId, query, queryEmbedding.size(), 
                embeddingString.substring(0, Math.min(50, embeddingString.length())));

            // 3. 执行向量相似度搜索
            List<DocumentChunk> results = chunkRepository.findSimilarByVector(knowledgeBaseId, embeddingString, topK);
            log.info("向量检索结果: 找到 {} 条记录", results.size());
            
            // 4. 计算相似度分数（将距离转换为相似度）
            return results.stream()
                .map(chunk -> {
                    double distance = calculateDistance(chunk.getEmbedding(), queryEmbedding);
                    double similarity = 1.0 - (distance / 2.0); // 将距离转换为相似度（0-1范围）
                    return new ChunkWithScore(chunk, Math.max(0, similarity));
                })
                .sorted((a, b) -> Double.compare(b.score, a.score))
                .collect(Collectors.toList());

        } catch (Exception e) {
            log.error("向量检索失败: knowledgeBaseId={}, query={}", knowledgeBaseId, query, e);
            return Collections.emptyList();
        }
    }
    
    /**
     * 计算两个向量的余弦距离
     */
    private double calculateDistance(String embeddingStr, List<Float> queryEmbedding) {
        if (embeddingStr == null || embeddingStr.isEmpty() || queryEmbedding == null) {
            return 2.0; // 最大距离
        }
        try {
            // 解析存储的向量字符串 [x,x,x,...]
            String trimmed = embeddingStr.trim();
            if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                trimmed = trimmed.substring(1, trimmed.length() - 1);
            }
            String[] parts = trimmed.split(",");
            
            // 计算余弦距离 = 1 - 余弦相似度
            double dotProduct = 0.0;
            double normA = 0.0;
            double normB = 0.0;
            
            int minLen = Math.min(parts.length, queryEmbedding.size());
            for (int i = 0; i < minLen; i++) {
                double a = Double.parseDouble(parts[i].trim());
                double b = queryEmbedding.get(i);
                dotProduct += a * b;
                normA += a * a;
                normB += b * b;
            }
            
            if (normA == 0.0 || normB == 0.0) {
                return 2.0;
            }
            
            double cosineSimilarity = dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
            // 余弦距离 = 1 - 余弦相似度，范围 [0, 2]
            return 1.0 - cosineSimilarity;
        } catch (Exception e) {
            log.error("计算向量距离失败", e);
            return 2.0;
        }
    }
    
    /**
     * 带分数的分片结果
     */
    private static class ChunkWithScore {
        final DocumentChunk chunk;
        final double score;
        
        ChunkWithScore(DocumentChunk chunk, double score) {
            this.chunk = chunk;
            this.score = score;
        }
    }

    /**
     * 全文检索 - 返回带分数的结果
     */
    private List<ChunkWithScore> searchByText(UUID knowledgeBaseId, String query, int topK) {
        List<DocumentChunk> results = chunkRepository.findByFullTextSearch(knowledgeBaseId, query, topK);
        
        // 使用中文感知的关键词提取
        List<String> keywords = extractKeywords(query);
        return results.stream()
            .map(chunk -> {
                String content = chunk.getContent().toLowerCase();
                int matchCount = 0;
                for (String keyword : keywords) {
                    if (content.contains(keyword.toLowerCase())) {
                        matchCount++;
                    }
                }
                // 分数 = 匹配关键词数 / 总关键词数，范围 [0, 1]
                double score = keywords.isEmpty() ? 0.0 : (double) matchCount / keywords.size();
                return new ChunkWithScore(chunk, score);
            })
            .sorted((a, b) -> Double.compare(b.score, a.score))
            .collect(Collectors.toList());
    }

    /**
     * 混合检索 - 返回带分数的结果
     */
    private List<ChunkWithScore> searchHybridWithScore(UUID knowledgeBaseId, String query, int topK, double vectorWeight) {
        try {
            // 1. 使用 DashScope 服务将查询文本向量化（与文档处理相同的服务）
            List<Float> queryEmbedding = dashScopeEmbeddingService.embedText(query);
            if (queryEmbedding == null || queryEmbedding.isEmpty()) {
                log.warn("[混合检索] 查询向量化失败，降级为全文检索: kbId={}, query={}", knowledgeBaseId, query);
                return searchByText(knowledgeBaseId, query, topK);
            }

            // 2. 转换为pgvector字符串格式
            String embeddingString = convertEmbeddingToString(queryEmbedding);
            
            if (embeddingString == null) {
                log.warn("[混合检索] 向量化结果转换失败，降级为全文检索: kbId={}, query={}", knowledgeBaseId, query);
                return searchByText(knowledgeBaseId, query, topK);
            }

            // 3. 分别执行向量检索和全文检索
            List<DocumentChunk> vectorResults = chunkRepository.findByHybridSearchVector(knowledgeBaseId, embeddingString, topK * 2);
            List<DocumentChunk> textResults = chunkRepository.findByHybridSearchText(knowledgeBaseId, query, topK * 2);
            
            log.info("[混合检索] 中间结果: kbId={}, vectorResults={}, textResults={}, vectorWeight={}", 
                knowledgeBaseId, vectorResults.size(), textResults.size(), vectorWeight);
            
            // 诊断：当两边都为空时，检查知识库中是否有文档分片
            if (vectorResults.isEmpty() && textResults.isEmpty()) {
                long chunkCount = chunkRepository.countByKnowledgeBaseId(knowledgeBaseId);
                log.warn("[混合检索] 向量和全文检索均无结果: kbId={}, query={}, 该知识库共有{}个文档分片", 
                    knowledgeBaseId, query, chunkCount);
                if (chunkCount == 0) {
                    log.warn("[混合检索] 知识库{}无文档分片，请确认文档已上传并处理", knowledgeBaseId);
                } else {
                    log.warn("[混合检索] 知识库{}有{}个分片但检索无结果，可能原因：1)分片未生成embedding 2)相似度低于阈值 3)ILIKE未匹配", 
                        knowledgeBaseId, chunkCount);
                }
            }

            // 4. 合并结果并计算综合分数（使用可配置权重）
            return mergeResultsWithScore(vectorResults, textResults, queryEmbedding, query, topK, vectorWeight);

        } catch (Exception e) {
            log.error("[混合检索] 失败，降级为全文检索: kbId={}, query={}, error={}", knowledgeBaseId, query, e.getMessage(), e);
            return searchByText(knowledgeBaseId, query, topK);
        }
    }

    /**
     * 合并向量检索和全文检索结果，计算综合分数
     * @param vectorWeight 向量检索权重 (0-1)，文本检索权重 = 1 - vectorWeight
     */
    private List<ChunkWithScore> mergeResultsWithScore(
            List<DocumentChunk> vectorResults, 
            List<DocumentChunk> textResults,
            List<Float> queryEmbedding,
            String query,
            int topK,
            double vectorWeight) {
        
        double textWeight = 1.0 - vectorWeight;
        Map<UUID, DocumentChunk> chunkMap = new HashMap<>();
        Map<UUID, Double> vectorScores = new HashMap<>();
        Map<UUID, Double> textScores = new HashMap<>();

        // 计算向量检索分数（基于语义相似度）
        for (int i = 0; i < vectorResults.size(); i++) {
            DocumentChunk chunk = vectorResults.get(i);
            UUID id = chunk.getId();
            chunkMap.put(id, chunk);
            
            // 计算真实的余弦相似度
            double similarity = calculateSimilarity(chunk.getEmbedding(), queryEmbedding);
            // 结合排名因素：相似度占70%，排名占30%
            double rankScore = 1.0 - ((double) i / Math.max(1, vectorResults.size())) * 0.3;
            double score = similarity * 0.7 + rankScore * 0.3;
            vectorScores.put(id, score);
        }

        // 计算全文检索分数（基于关键词匹配和TF-IDF风格）
        // 中文感知的关键词提取：保留中文字符，避免正则替换将中文全部清除
        List<String> keywords = extractKeywords(query);
        
        for (int i = 0; i < textResults.size(); i++) {
            DocumentChunk chunk = textResults.get(i);
            UUID id = chunk.getId();
            chunkMap.put(id, chunk);
            
            String content = chunk.getContent().toLowerCase();
            int contentLength = content.length();
            
            // BM25风格的关键词匹配分数
            double keywordScore = 0.0;
            for (String keyword : keywords) {
                int count = countOccurrences(content, keyword);
                if (count > 0) {
                    // TF-IDF风格: log(1 + tf) * idf
                    double tf = (double) count / Math.max(1, contentLength / 100.0);
                    keywordScore += Math.log(1 + tf);
                }
            }
            // 归一化到 0-1 范围
            keywordScore = keywords.isEmpty() ? 0.0 : Math.min(1.0, keywordScore / keywords.size());
            
            // 结合排名因素
            double rankScore = 1.0 - ((double) i / Math.max(1, textResults.size())) * 0.3;
            double score = keywordScore * 0.7 + rankScore * 0.3;
            textScores.put(id, score);
        }

        // 合并分数
        List<ChunkWithScore> merged = new ArrayList<>();
        for (UUID id : chunkMap.keySet()) {
            double vectorScore = vectorScores.getOrDefault(id, 0.0);
            double textScore = textScores.getOrDefault(id, 0.0);
            // 综合分数 = 向量分数 * 向量权重 + 文本分数 * 文本权重
            double finalScore = vectorScore * vectorWeight + textScore * textWeight;
            merged.add(new ChunkWithScore(chunkMap.get(id), finalScore));
        }

        // 按分数排序并返回前topK个
        List<ChunkWithScore> result = merged.stream()
                .sorted((a, b) -> Double.compare(b.score, a.score))
                .limit(topK)
                .collect(Collectors.toList());
        
        if (!result.isEmpty()) {
            ChunkWithScore top = result.get(0);
            log.info("[混合检索] 合并结果: totalMerged={}, returned={}, topScore={}", 
                merged.size(), result.size(), String.format("%.4f", top.score));
        }
        
        return result;
    }
    
    /**
     * 中文感知的关键词提取
     * 中文文本：使用双字滑动窗口分词 + 完整查询作为关键词
     * 非中文文本：使用空格分词
     */
    private List<String> extractKeywords(String query) {
        if (query == null || query.trim().isEmpty()) {
            return Collections.emptyList();
        }

        String trimmed = query.trim();
        boolean hasChinese = trimmed.matches(".*[\\u4e00-\\u9fff].*");

        if (hasChinese) {
            // 中文处理：提取有意义的片段
            List<String> keywords = new ArrayList<>();
            // 完整查询作为关键词（用于精确匹配）
            keywords.add(trimmed.toLowerCase());

            // 双字滑动窗口分词（bigram），提取中文片段
            StringBuilder chineseBuffer = new StringBuilder();
            for (int i = 0; i < trimmed.length(); i++) {
                char c = trimmed.charAt(i);
                if (c >= 0x4e00 && c <= 0x9fff) {
                    chineseBuffer.append(c);
                } else {
                    // 遇到非中文字符，处理缓冲区中的中文
                    addChineseBigrams(chineseBuffer, keywords);
                    chineseBuffer = new StringBuilder();
                }
            }
            // 处理末尾的中文缓冲
            addChineseBigrams(chineseBuffer, keywords);

            // 去重
            return keywords.stream().distinct().collect(Collectors.toList());
        } else {
            // 非中文处理：空格分词
            return Arrays.stream(trimmed.toLowerCase().split("\\s+"))
                    .filter(k -> k.length() > 1)
                    .collect(Collectors.toList());
        }
    }

    /**
     * 对中文字符串进行双字滑动窗口分词（bigram）
     */
    private void addChineseBigrams(StringBuilder chineseBuffer, List<String> keywords) {
        String chinese = chineseBuffer.toString();
        if (chinese.length() >= 2) {
            // 添加双字组合
            for (int i = 0; i <= chinese.length() - 2; i++) {
                keywords.add(chinese.substring(i, i + 2).toLowerCase());
            }
        }
        if (chinese.length() >= 4) {
            // 添加四字组合（适合中文四字词组）
            for (int i = 0; i <= chinese.length() - 4; i++) {
                keywords.add(chinese.substring(i, i + 4).toLowerCase());
            }
        }
    }

    private int countOccurrences(String text, String keyword) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(keyword, index)) != -1) {
            count++;
            index += keyword.length();
        }
        return count;
    }
    
    /**
     * 计算余弦相似度（直接返回相似度，不是距离）
     */
    private double calculateSimilarity(String embeddingStr, List<Float> queryEmbedding) {
        if (embeddingStr == null || embeddingStr.isEmpty() || queryEmbedding == null || queryEmbedding.isEmpty()) {
            return 0.0;
        }
        try {
            // 解析存储的向量字符串 [x,x,x,...]
            String trimmed = embeddingStr.trim();
            if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                trimmed = trimmed.substring(1, trimmed.length() - 1);
            }
            String[] parts = trimmed.split(",");
            
            // 计算余弦相似度
            double dotProduct = 0.0;
            double normA = 0.0;
            double normB = 0.0;
            
            int minLen = Math.min(parts.length, queryEmbedding.size());
            for (int i = 0; i < minLen; i++) {
                double a = Double.parseDouble(parts[i].trim());
                double b = queryEmbedding.get(i);
                dotProduct += a * b;
                normA += a * a;
                normB += b * b;
            }
            
            if (normA == 0.0 || normB == 0.0) {
                return 0.0;
            }
            
            // 余弦相似度范围 [-1, 1]，归一化到 [0, 1]
            double cosineSimilarity = dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
            return (cosineSimilarity + 1.0) / 2.0; // 归一化到 [0, 1]
        } catch (Exception e) {
            log.error("计算向量相似度失败", e);
            return 0.0;
        }
    }

    /**
     * 混合检索 - 使用RRF融合向量检索和全文检索结果（旧方法，保留兼容）
     */
    private List<DocumentChunk> searchHybrid(UUID knowledgeBaseId, String query, int topK) {
        try {
            // 1. 使用 DashScope 服务将查询文本向量化（与文档处理使用相同的服务）
            List<Float> queryEmbedding = dashScopeEmbeddingService.embedText(query);
            if (queryEmbedding == null || queryEmbedding.isEmpty()) {
                log.warn("查询向量化失败，降级为全文检索");
                return chunkRepository.findByFullTextSearch(knowledgeBaseId, query, topK);
            }

            // 2. 转换为pgvector字符串格式
            String embeddingString = convertEmbeddingToString(queryEmbedding);
            
            if (embeddingString == null) {
                log.warn("查询向量化结果为空，降级为全文检索");
                return chunkRepository.findByFullTextSearch(knowledgeBaseId, query, topK);
            }

            // 3. 分别执行向量检索和全文检索
            List<DocumentChunk> vectorResults = chunkRepository.findByHybridSearchVector(knowledgeBaseId, embeddingString, topK * 2);
            List<DocumentChunk> textResults = chunkRepository.findByHybridSearchText(knowledgeBaseId, query, topK * 2);
            
            log.info("混合检索中间结果: vectorResults={}, textResults={}", vectorResults.size(), textResults.size());

            // 4. 使用RRF (Reciprocal Rank Fusion) 合并结果
            return mergeResultsWithRRF(vectorResults, textResults, topK);

        } catch (Exception e) {
            log.error("混合检索失败，降级为全文检索: knowledgeBaseId={}, query={}", knowledgeBaseId, query, e);
            return chunkRepository.findByFullTextSearch(knowledgeBaseId, query, topK);
        }
    }

    /**
     * 使用RRF (Reciprocal Rank Fusion) 算法合并向量检索和全文检索结果
     * RRF分数 = Σ(1 / (k + rank)), k通常取60
     */
    private List<DocumentChunk> mergeResultsWithRRF(List<DocumentChunk> vectorResults, 
                                                      List<DocumentChunk> textResults, 
                                                      int topK) {
        final int RRF_K = 60;
        Map<UUID, DocumentChunk> chunkMap = new HashMap<>();
        Map<UUID, Double> rrfScores = new HashMap<>();

        // 计算向量检索的RRF分数
        for (int i = 0; i < vectorResults.size(); i++) {
            DocumentChunk chunk = vectorResults.get(i);
            UUID id = chunk.getId();
            chunkMap.put(id, chunk);
            // rank从1开始，所以加1
            double score = 1.0 / (RRF_K + i + 1);
            rrfScores.merge(id, score, Double::sum);
        }

        // 计算全文检索的RRF分数
        for (int i = 0; i < textResults.size(); i++) {
            DocumentChunk chunk = textResults.get(i);
            UUID id = chunk.getId();
            chunkMap.put(id, chunk);
            double score = 1.0 / (RRF_K + i + 1);
            rrfScores.merge(id, score, Double::sum);
        }

        // 按RRF分数排序并返回前topK个结果
        return rrfScores.entrySet().stream()
                .sorted(Map.Entry.<UUID, Double>comparingByValue().reversed())
                .limit(topK)
                .map(entry -> chunkMap.get(entry.getKey()))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    /**
     * 将List<Float>转换为pgvector字符串格式 [x,x,x,...]
     */
    private String convertEmbeddingToString(List<Float> embedding) {
        if (embedding == null || embedding.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < embedding.size(); i++) {
            sb.append(embedding.get(i));
            if (i < embedding.size() - 1) {
                sb.append(",");
            }
        }
        sb.append("]");
        return sb.toString();
    }

    /**
     * 更新知识库统计
     */
    private void updateKnowledgeBaseStats(UUID knowledgeBaseId) {
        KnowledgeBase kb = knowledgeBaseRepository.findById(knowledgeBaseId).orElse(null);
        if (kb != null) {
            long docCount = documentRepository.countByKnowledgeBaseIdAndStatus(knowledgeBaseId, "completed");
            long chunkCount = chunkRepository.countByKnowledgeBaseId(knowledgeBaseId);

            kb.setDocumentCount((int) docCount);
            kb.setChunkCount((int) chunkCount);
            knowledgeBaseRepository.save(kb);
        }
    }

    // ========== 转换方法 ==========

    private KnowledgeBaseDTO convertToDTO(KnowledgeBase kb) {
        String iconUrl = kb.getIconUrl();
        return KnowledgeBaseDTO.builder()
                .id(kb.getId())
                .workspaceId(kb.getWorkspaceId())
                .name(kb.getName())
                .nameEn(kb.getNameEn())
                .description(kb.getDescription())
                .iconUrl(iconUrl)
                .icon(iconUrl)  // 前端兼容字段
                .embeddingModel(kb.getEmbeddingModel())
                .documentCount(kb.getDocumentCount())
                .chunkCount(kb.getChunkCount())
                .status(kb.getStatus())
                .settings(kb.getSettings())
                .createdAt(kb.getCreatedAt())
                .updatedAt(kb.getUpdatedAt())
                .createdBy(kb.getCreatedBy())
                .build();
    }

    private DocumentDTO convertToDTO(Document doc) {
        return DocumentDTO.builder()
                .id(doc.getId())
                .knowledgeBaseId(doc.getKnowledgeBaseId())
                .fileName(doc.getFileName())
                .fileType(doc.getFileType())
                .fileSize(doc.getFileSize())
                .fileUrl(doc.getFileUrl())
                .metadata(doc.getMetadata())
                .status(doc.getStatus())
                .errorMessage(doc.getErrorMessage())
                .processedAt(doc.getProcessedAt())
                .createdAt(doc.getCreatedAt())
                .charCount(doc.getCharCount())
                .chunkCount(doc.getChunkCount())
                .build();
    }

    private SearchResultDTO convertToSearchResult(DocumentChunk chunk, double score) {
        // 查询文档名称
        String documentName = documentRepository.findById(chunk.getDocumentId())
                .map(Document::getFileName)
                .orElse("未知文档");

        return SearchResultDTO.builder()
                .id(chunk.getId())
                .documentId(chunk.getDocumentId())
                .knowledgeBaseId(chunk.getKnowledgeBaseId())
                .documentName(documentName)
                .content(chunk.getContent())
                .chunkIndex(chunk.getChunkIndex())
                .metadata(chunk.getMetadata())
                .score(score)
                .build();
    }

    // ========== 分片管理方法 ==========

    /**
     * 获取文档分片列表（分页）
     */
    public Page<DocumentChunk> listDocumentChunks(UUID knowledgeBaseId, UUID documentId, Pageable pageable) {
        // 验证文档是否存在且属于该知识库
        Document document = documentRepository.findById(documentId)
                .orElseThrow(() -> new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "文档不存在"));
        if (!document.getKnowledgeBaseId().equals(knowledgeBaseId)) {
            throw new BusinessException(ResultCode.ACCESS_DENIED, "文档不属于该知识库");
        }
        return chunkRepository.findByDocumentIdOrderByChunkIndexAsc(documentId, pageable);
    }

    /**
     * 获取单个分片详情
     */
    public DocumentChunk getDocumentChunk(UUID knowledgeBaseId, UUID documentId, UUID chunkId) {
        // 验证文档是否存在且属于该知识库
        Document document = documentRepository.findById(documentId)
                .orElseThrow(() -> new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "文档不存在"));
        if (!document.getKnowledgeBaseId().equals(knowledgeBaseId)) {
            throw new BusinessException(ResultCode.ACCESS_DENIED, "文档不属于该知识库");
        }
        return chunkRepository.findByIdAndDocumentId(chunkId, documentId)
                .orElseThrow(() -> new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "分片不存在"));
    }

    /**
     * 更新分片内容
     */
    @Transactional
    public DocumentChunk updateDocumentChunk(UUID knowledgeBaseId, UUID documentId, UUID chunkId, UpdateChunkRequest request) {
        DocumentChunk chunk = getDocumentChunk(knowledgeBaseId, documentId, chunkId);

        // 更新内容
        if (request.getContent() != null) {
            chunk.setContent(request.getContent());
            chunk.setCharCount(request.getContent().length());
        }

        // 更新关键词
        if (request.getKeywords() != null) {
            chunk.setKeywords(request.getKeywords());
        }

        // 更新启用状态
        if (request.getEnabled() != null) {
            chunk.setEnabled(request.getEnabled());
        }

        chunk.setUpdatedAt(LocalDateTime.now());

        // TODO: 如果内容变化较大，可能需要重新向量化
        // 这里简化处理，仅更新内容，不重新生成向量

        return chunkRepository.save(chunk);
    }

    /**
     * 删除分片
     */
    @Transactional
    public void deleteDocumentChunk(UUID knowledgeBaseId, UUID documentId, UUID chunkId) {
        DocumentChunk chunk = getDocumentChunk(knowledgeBaseId, documentId, chunkId);
        chunkRepository.delete(chunk);

        // 更新文档分片数量
        Document document = documentRepository.findById(documentId).orElse(null);
        if (document != null) {
            document.setChunkCount((int) chunkRepository.countByDocumentId(documentId));
            documentRepository.save(document);
        }

        // 更新知识库统计
        updateKnowledgeBaseStats(knowledgeBaseId);
    }

    /**
     * 重新分片文档
     */
    @Transactional
    public void rechunkDocument(UUID knowledgeBaseId, UUID documentId, RechunkRequest request) {
        Document document = documentRepository.findById(documentId)
                .orElseThrow(() -> new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "文档不存在"));
        if (!document.getKnowledgeBaseId().equals(knowledgeBaseId)) {
            throw new BusinessException(ResultCode.ACCESS_DENIED, "文档不属于该知识库");
        }

        // 删除现有分片
        chunkRepository.deleteByDocumentId(documentId);

        // 更新文档状态为处理中
        document.setStatus("processing");
        document.setChunkCount(0);
        documentRepository.save(document);

        // 发送重新分片消息
        DocumentEmbeddingMessage message = new DocumentEmbeddingMessage();
        message.setDocumentId(documentId);
        message.setKnowledgeBaseId(knowledgeBaseId);
        message.setSegmentMode(request.getSegmentMode());
        message.setChunkSize(request.getChunkSize());
        message.setChunkOverlap(request.getChunkOverlap());
        message.setSeparator(request.getSeparator());
        message.setMaxLength(request.getMaxLength());

        rocketMQTemplate.syncSend("document-embedding-topic",
                MessageBuilder.withPayload(message).build());

        log.info("重新分片任务已发送: documentId={}", documentId);
    }

    // Helper method to count chunks by document
    private long countByDocumentId(UUID documentId) {
        return chunkRepository.findByDocumentId(documentId).size();
    }

    /**
     * 创建分片
     */
    @Transactional
    public DocumentChunk createDocumentChunk(UUID knowledgeBaseId, UUID documentId, UpdateChunkRequest request) {
        // 验证文档是否存在且属于该知识库
        Document document = documentRepository.findById(documentId)
                .orElseThrow(() -> new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "文档不存在"));
        if (!document.getKnowledgeBaseId().equals(knowledgeBaseId)) {
            throw new BusinessException(ResultCode.ACCESS_DENIED, "文档不属于该知识库");
        }

        // 获取当前最大索引
        List<DocumentChunk> existingChunks = chunkRepository.findByDocumentId(documentId);
        int maxIndex = existingChunks.stream()
                .mapToInt(DocumentChunk::getChunkIndex)
                .max()
                .orElse(-1);

        // 创建新分片
        DocumentChunk chunk = new DocumentChunk();
        chunk.setId(UUID.randomUUID());
        chunk.setDocumentId(documentId);
        chunk.setKnowledgeBaseId(knowledgeBaseId);
        chunk.setContent(request.getContent());
        chunk.setCharCount(request.getContent().length());
        chunk.setKeywords(request.getKeywords());
        chunk.setChunkIndex(maxIndex + 1);
        chunk.setEnabled(true);
        chunk.setCreatedAt(LocalDateTime.now());
        chunk.setUpdatedAt(LocalDateTime.now());

        DocumentChunk saved = chunkRepository.save(chunk);

        // 更新文档分片数量
        document.setChunkCount((int) countByDocumentId(documentId));
        documentRepository.save(document);

        return saved;
    }

    /**
     * 重命名文档
     */
    @Transactional
    public void renameDocument(UUID documentId, String newFileName) {
        Document document = documentRepository.findById(documentId)
                .orElseThrow(() -> new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "文档不存在"));
        document.setFileName(newFileName);
        documentRepository.save(document);
    }

    /**
     * 同步处理文档（不使用 RocketMQ）
     */
    @Transactional
    public void processDocumentSync(UUID documentId, UUID knowledgeBaseId, DocumentProcessConfig config) {
        if (config == null) {
            config = new DocumentProcessConfig();
        }
        
        log.info("开始同步处理文档: documentId={}, segmentMode={}", documentId, config.getSegmentMode());

        try {
            // 1. 获取文档
            Document document = documentRepository.findById(documentId)
                    .orElseThrow(() -> new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "文档不存在: " + documentId));

            // 2. 更新文档状态为处理中
            document.setStatus("processing");
            documentRepository.save(document);

            // 3. 删除旧的向量（如果有）
            chunkRepository.deleteByDocumentId(document.getId());

            // 4. 文本分块
            String content = document.getContent();
            if (content == null || content.isEmpty()) {
                throw new BusinessException(ResultCode.SYSTEM_ERROR, "文档内容为空");
            }

            // 根据配置选择分段策略
            List<String> chunks;
            if ("custom".equals(config.getSegmentMode()) && config.getSeparator() != null) {
                // 自定义分段
                int maxLength = config.getMaxLength() != null ? config.getMaxLength() : 1000;
                chunks = textChunker.chunkBySeparator(content, config.getSeparator(), maxLength);
                log.info("文档自定义分块完成: 共{}个片段, separator={}, maxLength={}", 
                    chunks.size(), config.getSeparator(), maxLength);
            } else {
                // 自动分段
                int chunkSize = config.getChunkSize() != null ? config.getChunkSize() : 1000;
                int chunkOverlap = config.getChunkOverlap() != null ? config.getChunkOverlap() : 200;
                chunks = textChunker.chunkRecursive(content, chunkSize, chunkOverlap);
                log.info("文档自动分块完成: 共{}个片段, chunkSize={}, chunkOverlap={}", 
                    chunks.size(), chunkSize, chunkOverlap);
            }

            // 5. 更新文档分片数
            document.setChunkCount(chunks.size());
            document.setCharCount(content.length());
            documentRepository.save(document);

            // 6. 向量化并保存
            List<DocumentChunk> chunkEntities = new ArrayList<>();
            int totalTokens = 0;

            for (int i = 0; i < chunks.size(); i++) {
                String chunkContent = chunks.get(i);

                // 提取关键词
                List<String> keywords = textChunker.extractKeywords(chunkContent, 5);

                // 向量化
                List<Float> embeddingList = dashScopeEmbeddingService.embedText(chunkContent);
                int tokenCount = embeddingList != null ? embeddingList.size() : 0;
                totalTokens += tokenCount;

                // 将 List<Float> 转换为 pgvector 字符串格式 [x,x,x]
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

                // 创建分片实体
                DocumentChunk chunk = new DocumentChunk();
                chunk.setDocumentId(document.getId());
                chunk.setKnowledgeBaseId(knowledgeBaseId);
                chunk.setContent(chunkContent);
                chunk.setCharCount(chunkContent.length());
                chunk.setTokenCount(tokenCount);
                chunk.setKeywords(keywords);
                chunk.setEmbedding(embedding);
                chunk.setChunkIndex(i);
                chunk.setEnabled(true);
                chunk.setCreatedAt(LocalDateTime.now());
                chunk.setUpdatedAt(LocalDateTime.now());

                chunkEntities.add(chunk);
            }

            // 批量保存分片
            chunkRepository.saveAll(chunkEntities);
            log.info("文档向量化完成: 共{}个片段, 总token数={}", chunks.size(), totalTokens);

            // 7. 更新文档状态为已完成
            document.setStatus("completed");
            document.setProcessedAt(LocalDateTime.now());
            documentRepository.save(document);

            // 8. 更新知识库统计
            updateKnowledgeBaseStats(knowledgeBaseId);

            log.info("文档处理完成: documentId={}", documentId);

        } catch (Exception e) {
            log.error("文档处理失败: documentId={}", documentId, e);

            // 更新文档状态为失败
            try {
                Document document = documentRepository.findById(documentId).orElse(null);
                if (document != null) {
                    document.setStatus("failed");
                    document.setErrorMessage(e.getMessage());
                    documentRepository.save(document);
                }
            } catch (Exception ex) {
                log.error("更新文档失败状态出错", ex);
            }

            throw new BusinessException(ResultCode.SYSTEM_ERROR, "文档处理失败: " + e.getMessage());
        }
    }

    /**
     * 增量更新文档
     */
    @Transactional
    public IncrementalUpdateResultDTO incrementalUpdateDocument(
            UUID knowledgeBaseId,
            UUID documentId,
            String newContent,
            DocumentProcessConfig config) {
        
        return incrementalUpdateService.incrementalUpdate(documentId, knowledgeBaseId, newContent, config);
    }

    /**
     * 检查文档是否需要更新
     */
    public boolean checkNeedsUpdate(UUID documentId, String contentHash) {
        Document document = documentRepository.findById(documentId).orElse(null);
        if (document == null) {
            return true;
        }
        return !contentHash.equals(document.getContentHash());
    }

    /**
     * 预览文档分块效果
     * 根据分块配置返回分块结果预览，不实际存储
     */
    public ChunkPreviewDTO previewChunks(ChunkPreviewRequest request) {
        String content = request.getContent();
        if (content == null || content.trim().isEmpty()) {
            return ChunkPreviewDTO.builder()
                    .chunks(Collections.emptyList())
                    .totalChunks(0)
                    .totalChars(0)
                    .avgChunkSize(0.0)
                    .segmentMode(request.getSegmentMode())
                    .configSummary("")
                    .build();
        }

        // 根据分段模式选择分块策略
        List<String> chunks;
        String configSummary;

        if ("custom".equals(request.getSegmentMode()) && request.getSeparator() != null && !request.getSeparator().isEmpty()) {
            // 自定义分块
            int maxLength = request.getMaxLength() != null ? request.getMaxLength() : 1000;
            chunks = textChunker.chunkBySeparator(content, request.getSeparator(), maxLength);
            configSummary = String.format("自定义分块 - 分隔符: %s, 最大长度: %d", 
                    request.getSeparator(), maxLength);
        } else {
            // 自动分块
            int chunkSize = request.getChunkSize() != null ? request.getChunkSize() : 1000;
            int chunkOverlap = request.getChunkOverlap() != null ? request.getChunkOverlap() : 200;
            chunks = textChunker.chunkRecursive(content, chunkSize, chunkOverlap);
            configSummary = String.format("自动分块 - 分块大小: %d, 重叠: %d", 
                    chunkSize, chunkOverlap);
        }

        log.info("分块预览完成: 共{}个片段, mode={}", chunks.size(), request.getSegmentMode());

        // 构建分块列表
        List<ChunkPreviewDTO.ChunkItem> chunkItems = new ArrayList<>();
        int totalChars = 0;
        
        for (int i = 0; i < chunks.size(); i++) {
            String chunkContent = chunks.get(i);
            totalChars += chunkContent.length();
            
            // 预估 token 数（中文约1.5字符/token，英文约4字符/token）
            int tokenCount = (int) Math.ceil(chunkContent.length() / 2.0);
            
            chunkItems.add(ChunkPreviewDTO.ChunkItem.builder()
                    .index(i + 1)
                    .content(chunkContent)
                    .charCount(chunkContent.length())
                    .tokenCount(tokenCount)
                    .build());
        }

        // 计算平均分块大小
        double avgChunkSize = chunks.isEmpty() ? 0 : (double) totalChars / chunks.size();

        return ChunkPreviewDTO.builder()
                .chunks(chunkItems)
                .totalChunks(chunks.size())
                .totalChars(content.length())
                .avgChunkSize(Math.round(avgChunkSize * 100.0) / 100.0)
                .segmentMode(request.getSegmentMode())
                .configSummary(configSummary)
                .build();
    }
}
