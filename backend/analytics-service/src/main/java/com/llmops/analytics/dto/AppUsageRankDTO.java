package com.llmops.analytics.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.UUID;

/**
 * 应用使用排行
 */
@Data
@Builder
public class AppUsageRankDTO {

    private List<AppRank> rankings;

    @Data
    @Builder
    public static class AppRank {
        private UUID appId;
        private String appName;
        private Long tokenUsage;
        private Long apiCalls;
        private Integer activeUsers;
        private Integer rank;
    }
}
