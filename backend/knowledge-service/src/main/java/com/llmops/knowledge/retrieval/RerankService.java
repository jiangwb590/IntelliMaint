package com.llmops.knowledge.retrieval;

import com.llmops.knowledge.retrieval.Retriever.RetrievalResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
public class RerankService {

    public List<RetrievalResult> rerank(List<RetrievalResult> results, String query, int topK) {
        // 简化的 Rerank 实现
        // 实际应该调用 Cohere Rerank API 或本地 BGE-Reranker 模型

        return results.stream()
            .limit(topK)
            .collect(Collectors.toList());
    }

    private double calculateRelevanceScore(String query, String content) {
        // 简单的相关性计算
        String[] queryTerms = query.toLowerCase().split("\\s+");
        String contentLower = content.toLowerCase();

        long matchCount = 0;
        for (String term : queryTerms) {
            if (contentLower.contains(term)) {
                matchCount++;
            }
        }

        return (double) matchCount / queryTerms.length;
    }
}
