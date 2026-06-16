package com.llmops.knowledge.retrieval;

import lombok.Builder;
import lombok.Data;
import java.util.List;
import java.util.Map;

public interface Retriever {

    List<RetrievalResult> retrieve(String query, int topK, Map<String, Object> filter);

    @Data
    @Builder
    class RetrievalResult {
        private String id;
        private String content;
        private double score;
        private Map<String, Object> metadata;
        private String source;
    }
}
