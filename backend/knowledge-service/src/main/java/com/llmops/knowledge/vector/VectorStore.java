package com.llmops.knowledge.vector;

import lombok.Builder;
import lombok.Data;
import java.util.List;
import java.util.Map;

public interface VectorStore {

    void createCollection(String collectionName, int vectorSize);

    void deleteCollection(String collectionName);

    boolean collectionExists(String collectionName);

    String upsertVector(String collectionName, String id, List<Float> vector, Map<String, Object> payload);

    List<SearchResult> search(String collectionName, List<Float> queryVector, int limit, Map<String, Object> filter);

    void deleteVector(String collectionName, String id);

    @Data
    @Builder
    class SearchResult {
        private String id;
        private double score;
        private Map<String, Object> payload;
    }
}
