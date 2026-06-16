package com.llmops.common.web.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * AI 服务指标收集器
 * 收集 LLM 调用相关的指标
 */
@Slf4j
@Component
public class AIMetricsCollector {

    private final MeterRegistry meterRegistry;
    
    // 计数器缓存
    private final Map<String, Counter> counters = new ConcurrentHashMap<>();
    private final Map<String, Timer> timers = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> gauges = new ConcurrentHashMap<>();

    public AIMetricsCollector(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    /**
     * 记录 LLM 调用
     */
    public void recordLLMCall(String provider, String model, boolean success) {
        String counterName = success ? "llm.calls.success" : "llm.calls.failure";
        Counter counter = counters.computeIfAbsent(
                counterName + "." + provider + "." + model,
                k -> Counter.builder("llm_calls")
                        .tag("provider", provider)
                        .tag("model", model)
                        .tag("status", success ? "success" : "failure")
                        .description("LLM API call count")
                        .register(meterRegistry)
        );
        counter.increment();
    }

    /**
     * 记录 LLM 调用延迟
     */
    public void recordLLMLatency(String provider, String model, Duration duration) {
        Timer timer = timers.computeIfAbsent(
                "llm.latency." + provider + "." + model,
                k -> Timer.builder("llm_latency")
                        .tag("provider", provider)
                        .tag("model", model)
                        .description("LLM API call latency")
                        .register(meterRegistry)
        );
        timer.record(duration);
    }

    /**
     * 记录 Token 使用量
     */
    public void recordTokenUsage(String provider, String model, int inputTokens, int outputTokens) {
        // 输入 Token
        Counter inputCounter = counters.computeIfAbsent(
                "llm.tokens.input." + provider + "." + model,
                k -> Counter.builder("llm_tokens_input")
                        .tag("provider", provider)
                        .tag("model", model)
                        .description("LLM input token count")
                        .register(meterRegistry)
        );
        inputCounter.increment(inputTokens);

        // 输出 Token
        Counter outputCounter = counters.computeIfAbsent(
                "llm.tokens.output." + provider + "." + model,
                k -> Counter.builder("llm_tokens_output")
                        .tag("provider", provider)
                        .tag("model", model)
                        .description("LLM output token count")
                        .register(meterRegistry)
        );
        outputCounter.increment(outputTokens);
    }

    /**
     * 记录知识库检索
     */
    public void recordKnowledgeSearch(String knowledgeBaseId, boolean success, int resultCount) {
        Counter searchCounter = counters.computeIfAbsent(
                "knowledge.search." + knowledgeBaseId,
                k -> Counter.builder("knowledge_search")
                        .tag("knowledge_base_id", knowledgeBaseId)
                        .tag("status", success ? "success" : "failure")
                        .description("Knowledge base search count")
                        .register(meterRegistry)
        );
        searchCounter.increment();

        // 结果数量
        Counter resultCounter = counters.computeIfAbsent(
                "knowledge.search.results." + knowledgeBaseId,
                k -> Counter.builder("knowledge_search_results")
                        .tag("knowledge_base_id", knowledgeBaseId)
                        .description("Knowledge base search result count")
                        .register(meterRegistry)
        );
        resultCounter.increment(resultCount);
    }

    /**
     * 记录工作流执行
     */
    public void recordWorkflowExecution(String workflowId, boolean success, Duration duration) {
        Counter executionCounter = counters.computeIfAbsent(
                "workflow.execution." + workflowId,
                k -> Counter.builder("workflow_execution")
                        .tag("workflow_id", workflowId)
                        .tag("status", success ? "success" : "failure")
                        .description("Workflow execution count")
                        .register(meterRegistry)
        );
        executionCounter.increment();

        // 执行时间
        Timer executionTimer = timers.computeIfAbsent(
                "workflow.duration." + workflowId,
                k -> Timer.builder("workflow_duration")
                        .tag("workflow_id", workflowId)
                        .description("Workflow execution duration")
                        .register(meterRegistry)
        );
        executionTimer.record(duration);
    }

    /**
     * 记录对话消息
     */
    public void recordConversationMessage(String appId, String messageType) {
        Counter messageCounter = counters.computeIfAbsent(
                "conversation.message." + appId + "." + messageType,
                k -> Counter.builder("conversation_message")
                        .tag("app_id", appId)
                        .tag("message_type", messageType)
                        .description("Conversation message count")
                        .register(meterRegistry)
        );
        messageCounter.increment();
    }

    /**
     * 设置活跃连接数
     */
    public void setActiveConnections(int count) {
        AtomicLong gauge = gauges.computeIfAbsent(
                "connections.active",
                k -> {
                    AtomicLong g = new AtomicLong(0);
                    Gauge.builder("connections_active", g, AtomicLong::get)
                            .description("Number of active connections")
                            .register(meterRegistry);
                    return g;
                }
        );
        gauge.set(count);
    }

    /**
     * 设置队列大小
     */
    public void setQueueSize(String queueName, int size) {
        AtomicLong gauge = gauges.computeIfAbsent(
                "queue.size." + queueName,
                k -> {
                    AtomicLong g = new AtomicLong(0);
                    Gauge.builder("queue_size", g, AtomicLong::get)
                            .tag("queue", queueName)
                            .description("Queue size")
                            .register(meterRegistry);
                    return g;
                }
        );
        gauge.set(size);
    }
}
