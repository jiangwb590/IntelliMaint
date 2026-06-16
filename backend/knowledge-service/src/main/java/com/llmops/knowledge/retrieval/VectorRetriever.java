package com.llmops.knowledge.retrieval;

import com.llmops.knowledge.vector.VectorStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class VectorRetriever implements Retriever {

    private final VectorStore vectorStore;

    @Override
    public List<RetrievalResult> retrieve(String query, int topK, Map<String, Object> filter) {
        // 这里需要先将 query 转换为向量，暂时返回空列表
        // 实际实现需要调用 Embedding 服务
        List<Float> queryVector = getQueryEmbedding(query);

        String collectionName = (String) filter.getOrDefault("collection", "default");

        List<VectorStore.SearchResult> results = vectorStore.search(
            collectionName,
            queryVector,
            topK,
            filter
        );

        return results.stream()
            .map(this::convertToRetrievalResult)
            .collect(Collectors.toList());
    }

    private List<Float> getQueryEmbedding(String query) {
        // TODO: 调用 Embedding 服务
        return List.of();
    }

    private RetrievalResult convertToRetrievalResult(VectorStore.SearchResult result) {
        return RetrievalResult.builder()
            .id(result.getId())
            .content((String) result.getPayload().get("content"))
            .score(result.getScore())
            .metadata(result.getPayload())
            .source("vector")
            .build();
    }
}
