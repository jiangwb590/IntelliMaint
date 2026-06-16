package com.llmops.knowledge.dto;

import lombok.Builder;
import lombok.Data;
import java.util.List;
import java.util.Map;

@Data
@Builder
public class SearchResponse {
    private List<SearchResult> results;
    private Integer total;

    @Data
    @Builder
    public static class SearchResult {
        private String content;
        private Double score;
        private Map<String, Object> metadata;
    }
}
