package com.llmops.analytics.service;

import com.llmops.analytics.dto.*;
import com.llmops.analytics.entity.DailyActiveUser;
import com.llmops.analytics.entity.ModelUsageStats;
import com.llmops.analytics.entity.UsageStatistics;
import com.llmops.analytics.repository.DailyActiveUserRepository;
import com.llmops.analytics.repository.ModelUsageStatsRepository;
import com.llmops.analytics.repository.UsageStatisticsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 统计服务
 */
@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final UsageStatisticsRepository usageStatisticsRepository;
    private final DailyActiveUserRepository dailyActiveUserRepository;
    private final ModelUsageStatsRepository modelUsageStatsRepository;

    /**
     * 获取仪表板概览数据
     */
    public DashboardOverviewDTO getDashboardOverview(UUID workspaceId) {
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        LocalDate weekAgo = today.minusDays(7);
        LocalDate monthAgo = today.minusDays(30);

        // 今日数据
        Long todayToken = getTokenUsage(workspaceId, today, today);
        Long todayCalls = getApiCalls(workspaceId, today, today);
        Integer todayDau = getDau(workspaceId, today);

        // 昨日数据（用于计算环比）
        Long yesterdayToken = getTokenUsage(workspaceId, yesterday, yesterday);
        Long yesterdayCalls = getApiCalls(workspaceId, yesterday, yesterday);
        Integer yesterdayDau = getDau(workspaceId, yesterday);

        // 本周/本月数据
        Long weekToken = getTokenUsage(workspaceId, weekAgo, today);
        Long weekCalls = getApiCalls(workspaceId, weekAgo, today);
        Integer weekMau = dailyActiveUserRepository.findByWorkspaceIdAndStatDateBetweenOrderByStatDateAsc(
                workspaceId, monthAgo, today)
                .stream()
                .mapToInt(DailyActiveUser::getDau)
                .sum();

        Long monthToken = getTokenUsage(workspaceId, monthAgo, today);
        Long monthCalls = getApiCalls(workspaceId, monthAgo, today);

        return DashboardOverviewDTO.builder()
                .todayTokenUsage(todayToken)
                .weekTokenUsage(weekToken)
                .monthTokenUsage(monthToken)
                .tokenUsageTrend(calculateTrend(todayToken, yesterdayToken))
                .todayApiCalls(todayCalls)
                .weekApiCalls(weekCalls)
                .monthApiCalls(monthCalls)
                .apiCallsTrend(calculateTrend(todayCalls, yesterdayCalls))
                .todayDau(todayDau)
                .weekMau(weekMau)
                .dauTrend(calculateTrend((long) todayDau, (long) yesterdayDau))
                .build();
    }

    /**
     * 获取 Token 使用趋势
     */
    public TimeSeriesDataDTO getTokenUsageTrend(UUID workspaceId, LocalDate startDate, LocalDate endDate) {
        List<UsageStatistics> stats = usageStatisticsRepository
                .findByWorkspaceIdAndStatDateBetweenOrderByStatDate(workspaceId, startDate, endDate);

        List<TimeSeriesDataDTO.DataPoint> dataPoints = stats.stream()
                .map(s -> TimeSeriesDataDTO.DataPoint.builder()
                        .date(s.getStatDate())
                        .value(s.getTokenTotal())
                        .build())
                .toList();

        return TimeSeriesDataDTO.builder()
                .data(dataPoints)
                .build();
    }

    /**
     * 获取 API 调用趋势
     */
    public TimeSeriesDataDTO getApiCallsTrend(UUID workspaceId, LocalDate startDate, LocalDate endDate) {
        List<UsageStatistics> stats = usageStatisticsRepository
                .findByWorkspaceIdAndStatDateBetweenOrderByStatDate(workspaceId, startDate, endDate);

        List<TimeSeriesDataDTO.DataPoint> dataPoints = stats.stream()
                .map(s -> TimeSeriesDataDTO.DataPoint.builder()
                        .date(s.getStatDate())
                        .value(s.getApiCalls())
                        .build())
                .toList();

        return TimeSeriesDataDTO.builder()
                .data(dataPoints)
                .build();
    }

    /**
     * 获取活跃用户趋势
     */
    public TimeSeriesDataDTO getActiveUserTrend(UUID workspaceId, LocalDate startDate, LocalDate endDate) {
        List<DailyActiveUser> stats = dailyActiveUserRepository
                .findByWorkspaceIdAndStatDateBetweenOrderByStatDateAsc(workspaceId, startDate, endDate);

        List<TimeSeriesDataDTO.DataPoint> dataPoints = stats.stream()
                .map(s -> TimeSeriesDataDTO.DataPoint.builder()
                        .date(s.getStatDate())
                        .value((long) s.getDau())
                        .build())
                .toList();

        return TimeSeriesDataDTO.builder()
                .data(dataPoints)
                .build();
    }

    /**
     * 获取模型使用统计
     */
    public ModelUsageDTO getModelUsageStats(UUID workspaceId, LocalDate startDate, LocalDate endDate) {
        List<Object[]> aggregates = modelUsageStatsRepository
                .aggregateByModel(workspaceId, startDate, endDate);

        long totalCalls = aggregates.stream()
                .mapToLong(a -> (Long) a[1])
                .sum();

        List<ModelUsageDTO.ModelStats> stats = aggregates.stream()
                .map(a -> ModelUsageDTO.ModelStats.builder()
                        .modelName((String) a[0])
                        .callCount((Long) a[1])
                        .tokenTotal((Long) a[2])
                        .avgLatencyMs(a[3] instanceof BigDecimal ? ((BigDecimal) a[3]).doubleValue() : ((Number) a[3]).doubleValue())
                        .percentage(totalCalls > 0 ? ((Long) a[1]).doubleValue() / totalCalls * 100 : 0)
                        .build())
                .toList();

        return ModelUsageDTO.builder()
                .modelStats(stats)
                .build();
    }

    // ========== 应用级别统计方法 ==========

    /**
     * 获取应用仪表板概览
     */
    public DashboardOverviewDTO getAppDashboardOverview(UUID workspaceId, UUID appId) {
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        LocalDate weekAgo = today.minusDays(7);
        LocalDate monthAgo = today.minusDays(30);

        // 今日数据
        Long todayToken = getAppTokenUsage(workspaceId, appId, today, today);
        Long todayCalls = getAppApiCalls(workspaceId, appId, today, today);
        Integer todayDau = getAppDau(workspaceId, appId, today);
        Long todayConversations = getAppConversationCount(workspaceId, appId, today, today);

        // 昨日数据（用于计算环比）
        Long yesterdayToken = getAppTokenUsage(workspaceId, appId, yesterday, yesterday);
        Long yesterdayCalls = getAppApiCalls(workspaceId, appId, yesterday, yesterday);
        Integer yesterdayDau = getAppDau(workspaceId, appId, yesterday);

        // 本周/本月数据
        Long weekToken = getAppTokenUsage(workspaceId, appId, weekAgo, today);
        Long weekCalls = getAppApiCalls(workspaceId, appId, weekAgo, today);
        Long monthToken = getAppTokenUsage(workspaceId, appId, monthAgo, today);
        Long monthCalls = getAppApiCalls(workspaceId, appId, monthAgo, today);

        // 获取平均延迟
        Long avgLatency = getAppAvgLatency(workspaceId, appId, weekAgo, today);

        return DashboardOverviewDTO.builder()
                .todayTokenUsage(todayToken)
                .weekTokenUsage(weekToken)
                .monthTokenUsage(monthToken)
                .tokenUsageTrend(calculateTrend(todayToken, yesterdayToken))
                .todayApiCalls(todayCalls)
                .weekApiCalls(weekCalls)
                .monthApiCalls(monthCalls)
                .apiCallsTrend(calculateTrend(todayCalls, yesterdayCalls))
                .todayDau(todayDau)
                .dauTrend(calculateTrend((long) todayDau, (long) yesterdayDau))
                .todayConversations(todayConversations)
                .conversationTrend(0.0)
                .avgLatencyMs(avgLatency)
                .latencyTrend(0.0)
                .errorRate(0.0)
                .errorRateTrend(0.0)
                .build();
    }

    /**
     * 获取应用 Token 使用趋势
     */
    public TimeSeriesDataDTO getAppTokenUsageTrend(UUID workspaceId, UUID appId, LocalDate startDate, LocalDate endDate) {
        List<UsageStatistics> stats = usageStatisticsRepository
                .findByWorkspaceIdAndAppIdAndStatDateBetweenOrderByStatDate(
                        workspaceId, appId, startDate, endDate);

        List<TimeSeriesDataDTO.DataPoint> dataPoints = stats.stream()
                .map(s -> TimeSeriesDataDTO.DataPoint.builder()
                        .date(s.getStatDate())
                        .value(s.getTokenTotal())
                        .build())
                .toList();

        return TimeSeriesDataDTO.builder()
                .data(dataPoints)
                .build();
    }

    /**
     * 获取应用 API 调用趋势
     */
    public TimeSeriesDataDTO getAppApiCallsTrend(UUID workspaceId, UUID appId, LocalDate startDate, LocalDate endDate) {
        List<UsageStatistics> stats = usageStatisticsRepository
                .findByWorkspaceIdAndAppIdAndStatDateBetweenOrderByStatDate(
                        workspaceId, appId, startDate, endDate);

        List<TimeSeriesDataDTO.DataPoint> dataPoints = stats.stream()
                .map(s -> TimeSeriesDataDTO.DataPoint.builder()
                        .date(s.getStatDate())
                        .value(s.getApiCalls())
                        .build())
                .toList();

        return TimeSeriesDataDTO.builder()
                .data(dataPoints)
                .build();
    }

    /**
     * 获取应用活跃用户趋势
     */
    public TimeSeriesDataDTO getAppActiveUserTrend(UUID workspaceId, UUID appId, LocalDate startDate, LocalDate endDate) {
        List<DailyActiveUser> stats = dailyActiveUserRepository
                .findByWorkspaceIdAndAppIdAndStatDateBetween(workspaceId, appId, startDate, endDate);

        List<TimeSeriesDataDTO.DataPoint> dataPoints = stats.stream()
                .map(s -> TimeSeriesDataDTO.DataPoint.builder()
                        .date(s.getStatDate())
                        .value((long) s.getDau())
                        .build())
                .toList();

        return TimeSeriesDataDTO.builder()
                .data(dataPoints)
                .build();
    }

    /**
     * 获取应用模型使用统计
     */
    public ModelUsageDTO getAppModelUsageStats(UUID workspaceId, UUID appId, LocalDate startDate, LocalDate endDate) {
        List<ModelUsageStats> stats = modelUsageStatsRepository
                .findByWorkspaceIdAndAppIdAndStatDateBetween(workspaceId, appId, startDate, endDate);

        // 按模型聚合
        var aggregated = stats.stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        ModelUsageStats::getModelName,
                        java.util.stream.Collectors.summarizingLong(ModelUsageStats::getCallCount)
                ));

        long totalCalls = aggregated.values().stream()
                .mapToLong(java.util.LongSummaryStatistics::getSum)
                .sum();

        List<ModelUsageDTO.ModelStats> modelStats = aggregated.entrySet().stream()
                .map(e -> ModelUsageDTO.ModelStats.builder()
                        .modelName(e.getKey())
                        .callCount(e.getValue().getSum())
                        .tokenTotal(stats.stream()
                                .filter(s -> s.getModelName().equals(e.getKey()))
                                .mapToLong(ModelUsageStats::getTokenTotal)
                                .sum())
                        .avgLatencyMs(0.0)
                        .percentage(totalCalls > 0 ? e.getValue().getSum() * 100.0 / totalCalls : 0)
                        .build())
                .toList();

        return ModelUsageDTO.builder()
                .modelStats(modelStats)
                .build();
    }

    /**
     * 获取对话统计
     */
    public ConversationStatsDTO getConversationStats(UUID workspaceId, UUID appId, LocalDate startDate, LocalDate endDate) {
        List<DailyActiveUser> stats;
        if (appId != null) {
            stats = dailyActiveUserRepository
                    .findByWorkspaceIdAndAppIdAndStatDateBetween(workspaceId, appId, startDate, endDate);
        } else {
            stats = dailyActiveUserRepository
                    .findByWorkspaceIdAndStatDateBetween(workspaceId, startDate, endDate);
        }

        long totalConversations = stats.stream()
                .mapToLong(DailyActiveUser::getTotalConversations)
                .sum();
        long totalMessages = stats.stream()
                .mapToLong(DailyActiveUser::getTotalMessages)
                .sum();

        return ConversationStatsDTO.builder()
                .totalConversations(totalConversations)
                .totalMessages(totalMessages)
                .avgMessagesPerConversation(totalConversations > 0 ?
                        (double) totalMessages / totalConversations : 0)
                .avgResponseTimeMs(0L)
                .totalInputTokens(0L)
                .totalOutputTokens(0L)
                .totalTokens(0L)
                .build();
    }

    /**
     * 获取对话趋势
     */
    public TimeSeriesDataDTO getConversationTrend(UUID workspaceId, UUID appId, LocalDate startDate, LocalDate endDate) {
        List<DailyActiveUser> stats;
        if (appId != null) {
            stats = dailyActiveUserRepository
                    .findByWorkspaceIdAndAppIdAndStatDateBetween(workspaceId, appId, startDate, endDate);
        } else {
            stats = dailyActiveUserRepository
                    .findByWorkspaceIdAndStatDateBetween(workspaceId, startDate, endDate);
        }

        List<TimeSeriesDataDTO.DataPoint> dataPoints = stats.stream()
                .map(s -> TimeSeriesDataDTO.DataPoint.builder()
                        .date(s.getStatDate())
                        .value(s.getTotalConversations().longValue())
                        .build())
                .toList();

        return TimeSeriesDataDTO.builder()
                .data(dataPoints)
                .build();
    }

    /**
     * 获取成本统计
     */
    public CostStatsDTO getCostStats(UUID workspaceId, UUID appId, LocalDate startDate, LocalDate endDate) {
        // 获取模型使用统计用于计算成本
        List<ModelUsageStats> modelStats;
        if (appId != null) {
            modelStats = modelUsageStatsRepository
                    .findByWorkspaceIdAndAppIdAndStatDateBetween(workspaceId, appId, startDate, endDate);
        } else {
            modelStats = modelUsageStatsRepository
                    .findByWorkspaceIdAndStatDateBetween(workspaceId, startDate, endDate);
        }

        // 模型单价配置(每1000 tokens)
        java.util.Map<String, java.math.BigDecimal> modelPrices = java.util.Map.of(
                "qwen-max", new java.math.BigDecimal("0.02"),
                "qwen-plus", new java.math.BigDecimal("0.008"),
                "qwen-turbo", new java.math.BigDecimal("0.002"),
                "gpt-4", new java.math.BigDecimal("0.03"),
                "gpt-3.5-turbo", new java.math.BigDecimal("0.002")
        );

        // 按模型统计成本
        var costByModel = modelStats.stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        ModelUsageStats::getModelName,
                        java.util.stream.Collectors.summingLong(ModelUsageStats::getTokenTotal)
                ));

        java.math.BigDecimal totalCost = java.math.BigDecimal.ZERO;
        java.util.List<CostStatsDTO.ModelCost> modelCosts = new java.util.ArrayList<>();

        for (var entry : costByModel.entrySet()) {
            java.math.BigDecimal price = modelPrices.getOrDefault(entry.getKey(), new java.math.BigDecimal("0.01"));
            java.math.BigDecimal cost = price
                    .multiply(new java.math.BigDecimal(entry.getValue()))
                    .divide(new java.math.BigDecimal("1000"), 4, java.math.RoundingMode.HALF_UP);
            totalCost = totalCost.add(cost);
        }

        // 计算各模型占比
        for (var entry : costByModel.entrySet()) {
            java.math.BigDecimal price = modelPrices.getOrDefault(entry.getKey(), new java.math.BigDecimal("0.01"));
            java.math.BigDecimal cost = price
                    .multiply(new java.math.BigDecimal(entry.getValue()))
                    .divide(new java.math.BigDecimal("1000"), 4, java.math.RoundingMode.HALF_UP);

            double percentage = totalCost.compareTo(java.math.BigDecimal.ZERO) > 0 ?
                    cost.multiply(new java.math.BigDecimal("100"))
                            .divide(totalCost, 2, java.math.RoundingMode.HALF_UP)
                            .doubleValue() : 0;

            modelCosts.add(CostStatsDTO.ModelCost.builder()
                    .modelName(entry.getKey())
                    .cost(cost)
                    .percentage(percentage)
                    .inputCost(java.math.BigDecimal.ZERO)
                    .outputCost(cost)
                    .build());
        }

        // 每日成本趋势 - 按天计算实际成本（而不是Token数量）
        List<TimeSeriesDataDTO.DataPoint> dailyCostPoints = modelStats.stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        ModelUsageStats::getStatDate,
                        java.util.stream.Collectors.toList()
                ))
                .entrySet().stream()
                .sorted(java.util.Map.Entry.comparingByKey())
                .map(e -> {
                    // 计算当天的总成本
                    java.math.BigDecimal dayCost = e.getValue().stream()
                            .map(stat -> {
                                java.math.BigDecimal price = modelPrices.getOrDefault(
                                        stat.getModelName(), new java.math.BigDecimal("0.01"));
                                return price
                                        .multiply(new java.math.BigDecimal(stat.getTokenTotal()))
                                        .divide(new java.math.BigDecimal("1000"), 4, java.math.RoundingMode.HALF_UP);
                            })
                            .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
                    
                    return TimeSeriesDataDTO.DataPoint.builder()
                            .date(e.getKey())
                            .value(dayCost.multiply(new java.math.BigDecimal("100")).longValue())  // 转为分为单位
                            .build();
                })
                .toList();

        long days = java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate) + 1;

        return CostStatsDTO.builder()
                .totalCost(totalCost)
                .costTrend(0.0)
                .avgDailyCost(days > 0 ? totalCost.divide(new java.math.BigDecimal(days), 4, java.math.RoundingMode.HALF_UP) : java.math.BigDecimal.ZERO)
                .costByModel(modelCosts)
                .dailyCost(TimeSeriesDataDTO.builder().data(dailyCostPoints).build())
                .build();
    }

    /**
     * 获取用户活动统计
     */
    public UserActivityDTO getUserActivityStats(UUID workspaceId, UUID appId, LocalDate startDate, LocalDate endDate) {
        // 简化实现，实际应该查询用户表
        return UserActivityDTO.builder()
                .newUsers(0L)
                .activeUsers(0L)
                .retentionRate(0.0)
                .weeklyActiveUsers(0L)
                .monthlyActiveUsers(0L)
                .avgSessionDurationMinutes(0.0)
                .avgMessagesPerUser(0.0)
                .build();
    }

    /**
     * 获取插件使用统计
     */
    public PluginUsageDTO getPluginUsageStats(UUID workspaceId, UUID appId, LocalDate startDate, LocalDate endDate) {
        // 简化实现，实际应该查询插件调用记录
        return PluginUsageDTO.builder()
                .plugins(java.util.List.of())
                .totalCalls(0L)
                .avgSuccessRate(0.0)
                .build();
    }

    // ========== 辅助方法 ==========

    private Long getAppTokenUsage(UUID workspaceId, UUID appId, LocalDate startDate, LocalDate endDate) {
        Long total = usageStatisticsRepository
                .sumTokenTotalByWorkspaceAndAppAndDateRange(workspaceId, appId, startDate, endDate);
        return total != null ? total : 0L;
    }

    private Long getAppApiCalls(UUID workspaceId, UUID appId, LocalDate startDate, LocalDate endDate) {
        Long total = usageStatisticsRepository
                .sumApiCallsByWorkspaceAndAppAndDateRange(workspaceId, appId, startDate, endDate);
        return total != null ? total : 0L;
    }

    private Integer getAppDau(UUID workspaceId, UUID appId, LocalDate date) {
        return dailyActiveUserRepository
                .findByWorkspaceIdAndAppIdAndStatDate(workspaceId, appId, date)
                .map(DailyActiveUser::getDau)
                .orElse(0);
    }

    private Long getAppConversationCount(UUID workspaceId, UUID appId, LocalDate startDate, LocalDate endDate) {
        Long total = dailyActiveUserRepository
                .sumConversationsByWorkspaceAndAppAndDateRange(workspaceId, appId, startDate, endDate);
        return total != null ? total : 0L;
    }

    private Long getAppAvgLatency(UUID workspaceId, UUID appId, LocalDate startDate, LocalDate endDate) {
        Double avg = modelUsageStatsRepository
                .avgLatencyByWorkspaceAndAppAndDateRange(workspaceId, appId, startDate, endDate);
        return avg != null ? avg.longValue() : 0L;
    }

    /**
     * 记录使用情况（供消息队列消费）
     */
    public void recordUsage(UsageEvent event) {
        LocalDate statDate = LocalDate.now();

        // 更新或创建使用统计
        UsageStatistics stats = usageStatisticsRepository
                .findByWorkspaceIdAndAppIdAndUserIdAndStatDate(
                        event.workspaceId(), event.appId(), event.userId(), statDate)
                .orElse(new UsageStatistics());

        if (stats.getId() == null) {
            stats.setWorkspaceId(event.workspaceId());
            stats.setAppId(event.appId());
            stats.setUserId(event.userId());
            stats.setStatDate(statDate);
        }

        stats.setApiCalls(stats.getApiCalls() + 1);
        stats.setTokenInput(stats.getTokenInput() + event.inputTokens());
        stats.setTokenOutput(stats.getTokenOutput() + event.outputTokens());
        stats.setTokenTotal(stats.getTokenTotal() + event.inputTokens() + event.outputTokens());

        usageStatisticsRepository.save(stats);

        // 更新模型使用统计
        updateModelUsageStats(event, statDate);

        // 更新活跃用户统计
        updateActiveUserStats(event, statDate);
    }

    private void updateModelUsageStats(UsageEvent event, LocalDate statDate) {
        ModelUsageStats stats = modelUsageStatsRepository
                .findByWorkspaceIdAndAppIdAndModelNameAndStatDate(
                        event.workspaceId(), event.appId(), event.modelName(), statDate)
                .orElse(new ModelUsageStats());

        if (stats.getId() == null) {
            stats.setWorkspaceId(event.workspaceId());
            stats.setAppId(event.appId());
            stats.setModelName(event.modelName());
            stats.setStatDate(statDate);
        }

        stats.setCallCount(stats.getCallCount() + 1);
        stats.setTokenInput(stats.getTokenInput() + event.inputTokens());
        stats.setTokenOutput(stats.getTokenOutput() + event.outputTokens());
        stats.setTokenTotal(stats.getTokenTotal() + event.inputTokens() + event.outputTokens());

        modelUsageStatsRepository.save(stats);
    }

    private void updateActiveUserStats(UsageEvent event, LocalDate statDate) {
        DailyActiveUser stats = dailyActiveUserRepository
                .findByWorkspaceIdAndAppIdAndStatDate(event.workspaceId(), event.appId(), statDate)
                .orElse(new DailyActiveUser());

        if (stats.getId() == null) {
            stats.setWorkspaceId(event.workspaceId());
            stats.setAppId(event.appId());
            stats.setStatDate(statDate);
            stats.setDau(0);
        }

        // 统计口径：
        // - DAU (日活跃用户): 每次API调用视为一个活跃会话（WebApp用户匿名，按调用次数统计）
        // - 总对话数: 每次调用算作一个会话
        // - 总消息数: 每次调用包含用户输入和AI输出，算作2条消息
        stats.setDau(stats.getDau() + 1);  // 每次调用增加1个活跃计数
        stats.setTotalConversations(stats.getTotalConversations() + 1);
        stats.setTotalMessages(stats.getTotalMessages() + 2);  // 用户消息 + AI回复

        dailyActiveUserRepository.save(stats);
    }

    private Long getTokenUsage(UUID workspaceId, LocalDate startDate, LocalDate endDate) {
        Long total = usageStatisticsRepository
                .sumTokenTotalByWorkspaceAndDateRange(workspaceId, startDate, endDate);
        return total != null ? total : 0L;
    }

    private Long getApiCalls(UUID workspaceId, LocalDate startDate, LocalDate endDate) {
        Long total = usageStatisticsRepository
                .sumApiCallsByWorkspaceAndDateRange(workspaceId, startDate, endDate);
        return total != null ? total : 0L;
    }

    private Integer getDau(UUID workspaceId, LocalDate date) {
        return dailyActiveUserRepository
                .findByWorkspaceIdAndAppIdAndStatDate(workspaceId, null, date)
                .map(DailyActiveUser::getDau)
                .orElse(0);
    }

    private Double calculateTrend(Long current, Long previous) {
        if (previous == null || previous == 0) {
            return current > 0 ? 100.0 : 0.0;
        }
        return BigDecimal.valueOf((current - previous) * 100.0 / previous)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    /**
     * 使用事件
     */
    public record UsageEvent(UUID workspaceId, UUID appId, String userId,
                            String modelName, Long inputTokens, Long outputTokens,
                            Long latencyMs, Boolean isError) {}
}
