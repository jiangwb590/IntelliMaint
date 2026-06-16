package com.llmops.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

/**
 * 知识图谱相关DTO
 */
public class KnowledgeGraphDTO {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GraphNode {
        private UUID id;
        private String name;
        private String entityType;
        private String description;
        private UUID referenceId;
        /** ECharts symbolSize */
        private Integer symbolSize;
        /** ECharts category index */
        private Integer category;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GraphEdge {
        private UUID id;
        private UUID sourceId;
        private UUID targetId;
        private String relationType;
        private String label;
        private Double weight;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GraphData {
        private List<GraphNode> nodes;
        private List<GraphEdge> edges;
        private List<CategoryInfo> categories;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CategoryInfo {
        private String name;
        private String color;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateNodeRequest {
        private String name;
        private String entityType;
        private String description;
        private UUID referenceId;
        private String properties;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateEdgeRequest {
        private UUID sourceId;
        private UUID targetId;
        private String relationType;
        private String label;
        private Double weight;
    }
}
