package com.llmops.knowledge.service;

import com.llmops.knowledge.chunking.ChunkingStrategy;
import com.llmops.knowledge.embedding.EmbeddingService;
import com.llmops.knowledge.entity.Document;
import com.llmops.knowledge.parser.DocumentParser;
import com.llmops.knowledge.parser.ParserFactory;
import com.llmops.knowledge.repository.DocumentRepository;
import com.llmops.knowledge.retrieval.HybridRetriever;
import com.llmops.knowledge.retrieval.Retriever;
import com.llmops.knowledge.vector.VectorStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeService {

    private final DocumentRepository documentRepository;
    private final ParserFactory parserFactory;
    private final ChunkingStrategy chunkingStrategy;
    private final EmbeddingService embeddingService;
    private final VectorStore vectorStore;
    private final HybridRetriever hybridRetriever;

    @Transactional
    public UUID processDocument(UUID knowledgeBaseId, byte[] fileContent, String fileName) {
        try {
            // 1. 解析文档
            String fileType = parserFactory.getFileType(fileName);
            DocumentParser parser = parserFactory.getParser(fileType);
            DocumentParser.ParseResult parseResult = parser.parse(fileContent, fileName);

            // 2. 分块
            ChunkingStrategy.ChunkConfig config = ChunkingStrategy.ChunkConfig.builder()
                .chunkSize(500)
                .overlap(50)
                .build();
            List<ChunkingStrategy.Chunk> chunks = chunkingStrategy.chunk(parseResult.getText(), config);

            // 3. 向量化
            List<String> chunkTexts = chunks.stream()
                .map(ChunkingStrategy.Chunk::getText)
                .toList();
            List<List<Float>> embeddings = embeddingService.embedBatch(chunkTexts);

            // 4. 存储到向量数据库
            String collectionName = "kb_" + knowledgeBaseId;
            if (!vectorStore.collectionExists(collectionName)) {
                vectorStore.createCollection(collectionName, embeddingService.getDimension());
            }

            for (int i = 0; i < chunks.size(); i++) {
                Map<String, Object> payload = new HashMap<>();
                payload.put("content", chunks.get(i).getText());
                payload.put("fileName", fileName);
                payload.put("chunkIndex", i);

                vectorStore.upsertVector(
                    collectionName,
                    chunks.get(i).getId(),
                    embeddings.get(i),
                    payload
                );
            }

            log.info("Document processed: {} with {} chunks", fileName, chunks.size());
            return UUID.randomUUID();
        } catch (Exception e) {
            log.error("Failed to process document: {}", fileName, e);
            throw new RuntimeException("Failed to process document", e);
        }
    }

    public List<Retriever.RetrievalResult> search(UUID knowledgeBaseId, String query, int topK) {
        Map<String, Object> filter = new HashMap<>();
        filter.put("collection", "kb_" + knowledgeBaseId);

        return hybridRetriever.retrieve(query, topK, filter);
    }
}
