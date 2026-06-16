package com.llmops.knowledge.retrieval;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class HybridRetriever implements Retriever {

    private final VectorRetriever vectorRetriever;
    private final KeywordRetriever keywordRetriever;

    @Override
    public List<RetrievalResult> retrieve(String query, int topK, Map<String, Object> filter) {
        // 向量检索
        List<RetrievalResult> vectorResults = vectorRetriever.retrieve(query, topK, filter);

        // 关键词检索
        List<RetrievalResult> keywordResults = keywordRetriever.retrieve(query, topK, filter);

        // RRF (Reciprocal Rank Fusion) 融合
        return fuseResults(vectorResults, keywordResults, topK);
    }

    private List<RetrievalResult> fuseResults(
        List<RetrievalResult> vectorResults,
        List<RetrievalResult> keywordResults,
        int topK
    ) {
        Map<String, Double> scoreMap = new HashMap<>();
        Map<String, RetrievalResult> resultMap = new HashMap<>();

        int k = 60; // RRF 常数

        // 计算向量检索的 RRF 分数
        for (int i = 0; i < vectorResults.size(); i++) {
            RetrievalResult result = vectorResults.get(i);
            double rrfScore = 1.0 / (k + i + 1);
            scoreMap.merge(result.getId(), rrfScore, Double::sum);
            resultMap.put(result.getId(), result);
        }

        // 计算关键词检索的 RRF 分数
        for (int i = 0; i < keywordResults.size(); i++) {
            RetrievalResult result = keywordResults.get(i);
            double rrfScore = 1.0 / (k + i + 1);
            scoreMap.merge(result.getId(), rrfScore, Double::sum);
            resultMap.putIfAbsent(result.getId(), result);
        }

        // 按融合分数排序
        return scoreMap.entrySet().stream()
            .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
            .limit(topK)
            .map(entry -> {
                RetrievalResult result = resultMap.get(entry.getKey());
                result.setScore(entry.getValue());
                return result;
            })
            .collect(Collectors.toList());
    }
}
