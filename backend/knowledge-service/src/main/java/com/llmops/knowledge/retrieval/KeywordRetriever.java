package com.llmops.knowledge.retrieval;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Component
public class KeywordRetriever implements Retriever {

    @Override
    public List<RetrievalResult> retrieve(String query, int topK, Map<String, Object> filter) {
        // 简化的 BM25 实现
        // 实际应该从数据库或搜索引擎检索
        return new ArrayList<>();
    }

    private double calculateBM25Score(String query, String document) {
        // BM25 算法实现
        double k1 = 1.5;
        double b = 0.75;

        String[] queryTerms = query.toLowerCase().split("\\s+");
        String[] docTerms = document.toLowerCase().split("\\s+");

        double score = 0.0;
        for (String term : queryTerms) {
            int termFreq = countOccurrences(docTerms, term);
            if (termFreq > 0) {
                score += Math.log(1 + termFreq);
            }
        }

        return score;
    }

    private int countOccurrences(String[] terms, String target) {
        int count = 0;
        for (String term : terms) {
            if (term.equals(target)) count++;
        }
        return count;
    }
}
