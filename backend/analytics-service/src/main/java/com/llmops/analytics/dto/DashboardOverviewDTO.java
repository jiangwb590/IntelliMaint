package com.llmops.analytics.dto;

import lombok.Builder;
import lombok.Data;

/**
 * 仪表板概览数据
 */
@Data
@Builder
public class DashboardOverviewDTO {

    // Token 统计
    private Long todayTokenUsage;
    private Long weekTokenUsage;
    private Long monthTokenUsage;
    private Double tokenUsageTrend; // 环比增长百分比

    // API 调用统计
    private Long todayApiCalls;
    private Long weekApiCalls;
    private Long monthApiCalls;
    private Double apiCallsTrend;

    // 活跃用户
    private Integer todayDau;
    private Integer weekMau;
    private Double dauTrend;

    // 对话统计
    private Long todayConversations;
    private Long todayMessages;
    private Double conversationTrend;

    // 错误率
    private Double errorRate;
    private Double errorRateTrend;

    // 平均延迟
    private Long avgLatencyMs;
    private Double latencyTrend;
}
