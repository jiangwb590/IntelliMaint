package com.llmops.integration.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.integration.client.AIServiceClient;
import com.llmops.integration.client.AIServiceClient.ChatRequest;
import com.llmops.integration.client.AIServiceClient.ChatResponse;
import com.llmops.integration.dto.AiInsightDTO;
import com.llmops.integration.dto.OeeMetricsDTO;
import com.llmops.integration.dto.PerformanceStatsDTO;
import com.llmops.common.result.Result;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * AI洞察分析服务 - 基于实际效能数据调用LLM生成分析洞察
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiInsightService {

    private final AIServiceClient aiServiceClient;
    private final PerformanceService performanceService;
    private final OeeService oeeService;
    private final ObjectMapper objectMapper;

    private static final String SYSTEM_PROMPT = """
            你是制造业设备效能分析专家。根据提供的效能运营数据，生成3条深度分析洞察。

            要求：
            1. 基于数据事实进行分析，给出具体数值引用
            2. 洞察类型分布：至少1条danger（紧急风险）、1条warning（趋势预警）、1条info（优化建议）
            3. 每条洞察必须包含可操作的建议

            请严格按以下JSON数组格式返回，不要包含任何其他文字：
            [{"type":"danger或warning或info","title":"洞察标题","content":"详细分析内容","action":"建议操作"}]
            """;

    /**
     * 基于实际效能数据生成AI分析洞察
     * 结果按workspaceId缓存30分钟，空结果不缓存
     */
    @Cacheable(value = "ai-insights", key = "#workspaceId", unless = "#result.isEmpty()")
    public List<AiInsightDTO> generateInsights(UUID workspaceId) {
        try {
            // 1. 并行收集效能数据
            String contextData = buildContextData(workspaceId);
            log.info("[AI洞察] 已收集效能数据(长度={})，准备调用LLM", contextData.length());

            // 2. 构建请求
            ChatRequest request = new ChatRequest(
                    null, // 使用ai-service默认模型
                    List.of(
                            new ChatRequest.Message("system", SYSTEM_PROMPT),
                            new ChatRequest.Message("user", contextData)
                    ),
                    0.7,
                    1000,
                    false
            );

            // 3. 调用ai-service
            log.info("[AI洞察] 开始调用ai-service...");
            Result<ChatResponse> result = aiServiceClient.chatWithWorkspace(workspaceId, request);
            log.info("[AI洞察] ai-service返回: result={}, success={}, code={}, data={}",
                    result != null ? "non-null" : "null",
                    result != null ? result.isSuccess() : "N/A",
                    result != null ? result.getCode() : "N/A",
                    result != null && result.getData() != null ? "present" : "null");

            if (result == null) {
                log.warn("[AI洞察] LLM调用返回null");
                return Collections.emptyList();
            }
            if (!result.isSuccess()) {
                log.warn("[AI洞察] LLM调用失败: code={}, message={}", result.getCode(), result.getMessage());
                return Collections.emptyList();
            }
            if (result.getData() == null) {
                log.warn("[AI洞察] LLM返回data为null");
                return Collections.emptyList();
            }

            String content = result.getData().content();
            log.info("[AI洞察] LLM内容长度={}, 前100字符: {}",
                    content != null ? content.length() : 0,
                    content != null ? content.substring(0, Math.min(100, content.length())) : "null");
            if (content == null || content.isBlank()) {
                log.warn("[AI洞察] LLM返回内容为空");
                return Collections.emptyList();
            }

            // 4. 解析LLM返回的JSON
            List<AiInsightDTO> insights = parseInsights(content);
            log.info("[AI洞察] 成功生成{}条分析洞察", insights.size());
            return insights;

        } catch (Exception e) {
            log.error("[AI洞察] 生成AI洞察失败: {}", e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    /**
     * 并行构建效能数据上下文
     */
    private String buildContextData(UUID workspaceId) {
        StringBuilder sb = new StringBuilder();
        sb.append("以下是当前工作空间的设备效能运营数据，请据此生成分析洞察：\n\n");

        // 并行获取效能统计和OEE数据
        CompletableFuture<PerformanceStatsDTO> statsFuture = CompletableFuture.supplyAsync(
                () -> {
                    try {
                        return performanceService.getPerformanceStats(workspaceId, "week");
                    } catch (Exception e) {
                        log.warn("[AI洞察] 获取效能统计数据失败: {}", e.getMessage());
                        return null;
                    }
                });
        CompletableFuture<OeeMetricsDTO.OeeOverview> oeeFuture = CompletableFuture.supplyAsync(
                () -> {
                    try {
                        return oeeService.getWorkspaceOeeOverview(workspaceId);
                    } catch (Exception e) {
                        log.warn("[AI洞察] 获取OEE数据失败: {}", e.getMessage());
                        return null;
                    }
                });

        // 等待两个数据源都返回
        CompletableFuture.allOf(statsFuture, oeeFuture).join();

        PerformanceStatsDTO stats = statsFuture.join();
        OeeMetricsDTO.OeeOverview oee = oeeFuture.join();

        // 构建效能统计摘要
        if (stats != null) {
            sb.append("=== 核心KPI ===\n");
            appendIfNotNull(sb, "MTTR(平均修复时间)", stats.getMttr(), "小时");
            appendIfNotNull(sb, "MTTR趋势", stats.getMttrTrend(), "%");
            appendIfNotNull(sb, "MTBF(平均故障间隔)", stats.getMtbf(), "小时");
            appendIfNotNull(sb, "MTBF趋势", stats.getMtbfTrend(), "%");
            appendIfNotNull(sb, "一次修复率", stats.getFirstFixRate(), "%");
            appendIfNotNull(sb, "本周工单数", stats.getWeeklyWorkOrderCount(), "件");
            appendIfNotNull(sb, "AI诊断准确率", stats.getAiDiagnosisAccuracy(), "%");
            sb.append("\n");

            if (stats.getFaultTypeDistribution() != null && !stats.getFaultTypeDistribution().isEmpty()) {
                sb.append("=== 故障类型分布(TOP5) ===\n");
                stats.getFaultTypeDistribution().stream().limit(5).forEach(ft ->
                        sb.append(String.format("- %s: %d次(%.1f%%)\n", ft.getTypeName(), ft.getCount(), ft.getPercentage())));
                sb.append("\n");
            }

            if (stats.getAiDiagnosisMetrics() != null) {
                PerformanceStatsDTO.AIDiagnosisMetrics m = stats.getAiDiagnosisMetrics();
                sb.append("=== AI诊断效能 ===\n");
                appendIfNotNull(sb, "诊断准确率", m.getAccuracy(), "%");
                appendIfNotNull(sb, "平均诊断时间", m.getAvgDiagnosisTime(), "分钟");
                sb.append("\n");
            }
        }

        // 构建OEE摘要（只保留汇总，去掉逐设备明细）
        if (oee != null) {
            sb.append("=== OEE综合效率 ===\n");
            appendIfNotNull(sb, "平均OEE", oee.getAvgOee(), "%");
            appendIfNotNull(sb, "平均可用率", oee.getAvgAvailability(), "%");
            appendIfNotNull(sb, "平均性能率", oee.getAvgPerformance(), "%");
            appendIfNotNull(sb, "平均质量率", oee.getAvgQuality(), "%");
            if (oee.getEquipmentCount() != null) {
                sb.append("设备数量: ").append(oee.getEquipmentCount()).append("\n");
            }
            // 只列出OEE最低的3台设备
            if (oee.getEquipmentList() != null && !oee.getEquipmentList().isEmpty()) {
                sb.append("OEE最低设备:\n");
                oee.getEquipmentList().stream()
                        .sorted(Comparator.comparingDouble(e -> e.getOeeRate() != null ? e.getOeeRate() : 100))
                        .limit(3)
                        .forEach(eq -> sb.append(String.format("- %s: OEE=%.1f%%\n",
                                eq.getEquipmentName(),
                                eq.getOeeRate() != null ? eq.getOeeRate() : 0)));
            }
            sb.append("\n");
        }

        return sb.toString();
    }

    private void appendIfNotNull(StringBuilder sb, String label, Number value, String unit) {
        if (value != null) {
            sb.append(label).append(": ").append(value).append(unit).append("\n");
        }
    }

    /**
     * 解析LLM返回的JSON洞察
     */
    private List<AiInsightDTO> parseInsights(String content) {
        try {
            // 尝试提取JSON数组部分（LLM可能在JSON前后添加说明文字）
            String json = content.trim();
            int start = json.indexOf('[');
            int end = json.lastIndexOf(']');
            if (start >= 0 && end > start) {
                json = json.substring(start, end + 1);
            }

            List<Map<String, String>> rawList = objectMapper.readValue(json, new TypeReference<>() {});
            List<AiInsightDTO> insights = new ArrayList<>();
            for (Map<String, String> item : rawList) {
                insights.add(AiInsightDTO.builder()
                        .type(item.getOrDefault("type", "info"))
                        .title(item.getOrDefault("title", ""))
                        .content(item.getOrDefault("content", ""))
                        .action(item.getOrDefault("action", ""))
                        .build());
            }
            return insights;
        } catch (Exception e) {
            log.warn("[AI洞察] 解析LLM返回JSON失败，尝试修复: {}", e.getMessage());
            return tryLenientParse(content);
        }
    }

    /**
     * 宽松解析：当LLM返回非标准格式时的降级处理
     */
    private List<AiInsightDTO> tryLenientParse(String content) {
        // 如果完全无法解析，将整段文本作为一条info洞察返回
        if (content != null && !content.isBlank()) {
            return List.of(AiInsightDTO.builder()
                    .type("info")
                    .title("AI分析摘要")
                    .content(content.length() > 500 ? content.substring(0, 500) + "..." : content)
                    .action("查看详细数据")
                    .build());
        }
        return Collections.emptyList();
    }
}
