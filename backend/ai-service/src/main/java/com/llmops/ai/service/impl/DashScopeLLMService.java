package com.llmops.ai.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.ai.config.AIModelConfig;
import com.llmops.ai.dto.*;
import com.llmops.ai.service.LLMService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import io.netty.channel.ChannelOption;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 阿里百炼 DashScope 实现
 * 支持 Qwen、通义千问等模型
 */
@Slf4j
@Service("dashscopeLLMService")
@ConditionalOnProperty(name = "ai.dashscope.enabled", havingValue = "true")
public class DashScopeLLMService implements LLMService {

    private static final String BASE_URL = "https://dashscope.aliyuncs.com/api/v1";
    private static final String DEFAULT_MODEL = "qwen-turbo";

    @Autowired
    private AIModelConfig config;

    @Autowired
    private ObjectMapper objectMapper;

    private WebClient webClient;

    @Autowired
    public void setWebClient(WebClient.Builder webClientBuilder) {
        HttpClient httpClient = HttpClient.create()
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 10000)
                .responseTimeout(Duration.ofSeconds(120));
        this.webClient = webClientBuilder
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .baseUrl(BASE_URL)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(10 * 1024 * 1024))
                .build();
    }

    /**
     * 带重试机制的 WebClient 调用
     */
    private Flux<String> callWithRetry(Map<String, Object> requestBody, String path, String apiKey) {
        return webClient.post()
                .uri(path)
                .header("Authorization", "Bearer " + apiKey)
                .header("X-DashScope-SSE", "enable")
                .bodyValue(requestBody)
                .retrieve()
                .bodyToFlux(String.class)
                .retryWhen(reactor.util.retry.Retry.backoff(3, java.time.Duration.ofSeconds(1))
                        .maxBackoff(java.time.Duration.ofSeconds(10))
                        .filter(throwable -> {
                            // 只重试网络相关错误
                            String errorMsg = throwable.getMessage();
                            boolean shouldRetry = errorMsg != null && (
                                    errorMsg.contains("Connection reset") ||
                                    errorMsg.contains("Connection refused") ||
                                    errorMsg.contains("timeout") ||
                                    errorMsg.contains("ConnectException") ||
                                    errorMsg.contains("SocketException")
                            );
                            if (shouldRetry) {
                                log.warn("检测到网络错误，将进行重试: {}", errorMsg);
                            }
                            return shouldRetry;
                        })
                        .doBeforeRetry(retrySignal -> 
                                log.info("第 {} 次重试...", retrySignal.totalRetries() + 1)
                        )
                )
                .onErrorResume(e -> {
                    log.error("重试3次后仍然失败: {}", e.getMessage());
                    return Flux.error(new RuntimeException("流式对话调用失败: " + e.getMessage(), e));
                });
    }

    @Override
    public String getProvider() {
        return "dashscope";
    }

    @Override
    public ChatResponse chat(ChatRequest request) {
        try {
            String apiKey = config.getDashscope().getApiKey();
            if (apiKey == null || apiKey.isEmpty()) {
                throw new RuntimeException("DashScope API Key 未配置");
            }

            // 构建请求体
            Map<String, Object> requestBody = buildChatRequestBody(request);
            
            // 打印完整请求体用于调试
            log.info("DashScope API 请求体: {}", objectMapper.writeValueAsString(requestBody));
            if (request.getTools() != null && !request.getTools().isEmpty()) {
                log.info("DashScope 工具定义数量: {}", request.getTools().size());
                for (int i = 0; i < request.getTools().size(); i++) {
                    log.info("工具 {}: {}", i, request.getTools().get(i));
                }
            }

            // 发送请求
            String response = webClient.post()
                    .uri("/services/aigc/text-generation/generation")
                    .header("Authorization", "Bearer " + apiKey)
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            // 打印响应用于调试
            log.info("DashScope API 完整响应: {}", response);

            // 解析响应
            return parseChatResponse(response);

        } catch (Exception e) {
            log.error("DashScope 对话调用失败", e);
            throw new RuntimeException("对话调用失败: " + e.getMessage(), e);
        }
    }

    @Override
    public Flux<String> chatStream(ChatRequest request) {
        log.info("DashScope 流式对话开始: model={}", request.getModel());
        
        try {
            String apiKey = config.getDashscope().getApiKey();
            if (apiKey == null || apiKey.isEmpty()) {
                log.error("DashScope API Key 未配置");
                return Flux.error(new RuntimeException("DashScope API Key 未配置"));
            }

            // 构建请求体
            Map<String, Object> requestBody = buildChatRequestBody(request);
            
            // 增量输出参数放在 parameters 中
            Map<String, Object> parameters = (Map<String, Object>) requestBody.get("parameters");
            if (parameters == null) {
                parameters = new HashMap<>();
                requestBody.put("parameters", parameters);
            }
            parameters.put("incremental_output", true);  // 启用增量输出，实现打字机效果
            
            log.info("DashScope 请求体: {}", requestBody);
            log.info("DashScope 工具定义: {}", request.getTools());

            // 发送流式请求 - 使用 X-DashScope-SSE header 启用流式输出，带重试机制
            String apiKeyFinal = apiKey; // final variable for lambda
            return callWithRetry(requestBody, "/services/aigc/text-generation/generation", apiKeyFinal)
                    .doOnNext(line -> log.debug("DashScope 原始响应: {}", line))
                    .flatMap(this::parseStreamResponse)
                    .doOnNext(content -> log.debug("DashScope 解析内容: {}", content))
                    .onErrorResume(e -> {
                        log.error("DashScope 流式对话调用失败", e);
                        return Flux.error(new RuntimeException("流式对话调用失败: " + e.getMessage(), e));
                    });

        } catch (Exception e) {
            log.error("DashScope 流式对话调用失败", e);
            return Flux.error(new RuntimeException("流式对话调用失败: " + e.getMessage(), e));
        }
    }

    @Override
    public EmbeddingResponse embed(EmbeddingRequest request) {
        try {
            String apiKey = config.getDashscope().getApiKey();
            if (apiKey == null || apiKey.isEmpty()) {
                throw new RuntimeException("DashScope API Key 未配置");
            }

            // 构建请求体
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", request.getModel() != null ? request.getModel() : "text-embedding-v2");

            Map<String, Object> input = new HashMap<>();
            input.put("texts", request.getInputs());
            requestBody.put("input", input);

            Map<String, Object> parameters = new HashMap<>();
            parameters.put("text_type", "document");
            requestBody.put("parameters", parameters);

            // 发送请求
            String response = webClient.post()
                    .uri("/services/embeddings/text-embedding/text-embedding")
                    .header("Authorization", "Bearer " + apiKey)
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            // 解析响应
            return parseEmbeddingResponse(response);

        } catch (Exception e) {
            log.error("DashScope 向量化调用失败", e);
            throw new RuntimeException("向量化调用失败: " + e.getMessage(), e);
        }
    }

    @Override
    public ModelInfo getModelInfo() {
        return ModelInfo.builder()
                .provider("dashscope")
                .providerName("阿里百炼 DashScope")
                .available(validateConfig())
                .models(List.of(
                        ModelInfo.Model.builder()
                                .id("qwen-turbo")
                                .name("通义千问 Turbo")
                                .description("快速、经济的模型")
                                .maxContextLength(8192)
                                .supportStreaming(true)
                                .supportEmbedding(false)
                                .build(),
                        ModelInfo.Model.builder()
                                .id("qwen-plus")
                                .name("通义千问 Plus")
                                .description("性能均衡的模型")
                                .maxContextLength(32768)
                                .supportStreaming(true)
                                .supportEmbedding(false)
                                .build(),
                        ModelInfo.Model.builder()
                                .id("qwen-max")
                                .name("通义千问 Max")
                                .description("最强性能的模型")
                                .maxContextLength(32768)
                                .supportStreaming(true)
                                .supportEmbedding(false)
                                .build(),
                        ModelInfo.Model.builder()
                                .id("text-embedding-v2")
                                .name("文本向量化 v2")
                                .description("文本向量化模型")
                                .maxContextLength(2048)
                                .supportStreaming(false)
                                .supportEmbedding(true)
                                .build()
                ))
                .build();
    }

    @Override
    public boolean validateConfig() {
        String apiKey = config.getDashscope().getApiKey();
        return apiKey != null && !apiKey.isEmpty();
    }

    /**
     * 构建对话请求体
     */
    private Map<String, Object> buildChatRequestBody(ChatRequest request) {
        Map<String, Object> requestBody = new HashMap<>();

        // 模型
        String model = request.getModel() != null ? request.getModel() : DEFAULT_MODEL;
        requestBody.put("model", model);

        // 输入
        Map<String, Object> input = new HashMap<>();
        List<Map<String, Object>> messages = new ArrayList<>();

        // 转换消息列表
        if (request.getMessages() != null) {
            for (ChatRequest.Message msg : request.getMessages()) {
                Map<String, Object> messageMap = new HashMap<>();
                messageMap.put("role", msg.getRole());
                if (msg.getContent() != null) {
                    messageMap.put("content", msg.getContent());
                }
                // 支持工具调用消息 - toolCalls 现在是 List<Map<String, Object>>
                if (msg.getToolCalls() != null && !msg.getToolCalls().isEmpty()) {
                    messageMap.put("tool_calls", msg.getToolCalls());
                    log.info("消息包含工具调用: role={}, tool_calls={}", msg.getRole(), msg.getToolCalls());
                }
                if (msg.getToolCallId() != null) {
                    messageMap.put("tool_call_id", msg.getToolCallId());
                    log.info("工具结果消息: tool_call_id={}", msg.getToolCallId());
                }
                messages.add(messageMap);
            }
        }

        input.put("messages", messages);
        requestBody.put("input", input);

        // 参数
        Map<String, Object> parameters = new HashMap<>();
        if (request.getTemperature() != null) {
            parameters.put("temperature", request.getTemperature());
        }
        if (request.getMaxTokens() != null) {
            parameters.put("max_tokens", request.getMaxTokens());
        }
        // 添加 repetition_penalty 减少重复生成
        parameters.put("repetition_penalty", 1.1);
        parameters.put("result_format", "message");  // 使用 message 格式以支持工具调用
        requestBody.put("parameters", parameters);
        
                    // 添加工具定义
                    if (request.getTools() != null && !request.getTools().isEmpty()) {
                        requestBody.put("tools", request.getTools());
                        log.info("添加工具定义: {} 个工具", request.getTools().size());
                        for (Map<String, Object> tool : request.getTools()) {
                            log.info("工具: {}", tool);
                        }
                    }
        return requestBody;
    }

    /**
     * 解析对话响应
     */
    private ChatResponse parseChatResponse(String response) throws Exception {
        JsonNode root = objectMapper.readTree(response);
        
        // 检查错误响应
        if (root.has("code") && root.has("message")) {
            String errorCode = root.path("code").asText();
            String errorMsg = root.path("message").asText();
            throw new RuntimeException("DashScope API 错误: " + errorCode + " - " + errorMsg);
        }
        
        JsonNode output = root.path("output");
        JsonNode choices = output.path("choices");

        if (choices.isArray() && choices.size() > 0) {
            JsonNode firstChoice = choices.get(0);
            JsonNode message = firstChoice.path("message");
            String content = message.path("content").asText();
            String finishReason = firstChoice.path("finish_reason").asText("stop");
            
            // 处理工具调用
            JsonNode toolCalls = message.path("tool_calls");
            ChatResponse.Message.MessageBuilder messageBuilder = ChatResponse.Message.builder()
                    .role("assistant")
                    .content(content != null ? content : "");
            
            if (toolCalls != null && !toolCalls.isMissingNode() && toolCalls.isArray()) {
                messageBuilder.toolCalls(toolCalls);
                log.info("DashScope 返回工具调用: {} 个工具", toolCalls.size());
            }
            
            return ChatResponse.builder()
                    .id(root.path("request_id").asText())
                    .model(output.path("model").asText())
                    .choices(List.of(
                            ChatResponse.Choice.builder()
                                    .index(0)
                                    .message(messageBuilder.build())
                                    .finishReason(finishReason)
                                    .build()
                    ))
                    .build();
        }
        
        // 尝试其他可能的响应格式
        if (output.has("text")) {
            // 旧版 API 格式
            String content = output.path("text").asText();
            return ChatResponse.builder()
                    .id(root.path("request_id").asText())
                    .choices(List.of(
                            ChatResponse.Choice.builder()
                                    .index(0)
                                    .message(ChatResponse.Message.builder()
                                            .role("assistant")
                                            .content(content)
                                            .build())
                                    .finishReason("stop")
                                    .build()
                    ))
                    .build();
        }

        throw new RuntimeException("无效的响应格式: " + response);
    }

    /**
     * 解析流式响应
     */
    private Flux<String> parseStreamResponse(String line) {
        try {
            if (line.startsWith("data:")) {
                line = line.substring(5).trim();
            }

            if (line.equals("[DONE]")) {
                return Flux.empty();
            }

            JsonNode root = objectMapper.readTree(line);
            JsonNode output = root.path("output");
            
            // DashScope 格式: output.text
            if (output.has("text")) {
                String text = output.path("text").asText();
                if (text != null && !text.isEmpty()) {
                    log.debug("DashScope text: {}", text);
                    return Flux.just(text);
                }
            }
            
            // DashScope 格式: output.choices (流式)
            JsonNode choices = output.path("choices");
            if (choices.isArray() && choices.size() > 0) {
                JsonNode choice = choices.get(0);
                
                // 尝试 delta 格式（增量）
                JsonNode delta = choice.path("delta");
                if (!delta.isMissingNode()) {
                    String content = delta.path("content").asText();
                    if (content != null && !content.isEmpty()) {
                        return Flux.just(content);
                    }
                }
                
                // 尝试 message 格式（完整消息）
                JsonNode message = choice.path("message");
                if (!message.isMissingNode()) {
                    String content = message.path("content").asText();
                    if (content != null && !content.isEmpty()) {
                        return Flux.just(content);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("解析流式响应失败: {}", line, e);
        }
        return Flux.empty();
    }

    /**
     * 解析向量化响应
     */
    private EmbeddingResponse parseEmbeddingResponse(String response) throws Exception {
        JsonNode root = objectMapper.readTree(response);
        JsonNode output = root.path("output");
        JsonNode embeddings = output.path("embeddings");

        List<EmbeddingResponse.Embedding> embeddingList = new ArrayList<>();
        if (embeddings.isArray()) {
            for (JsonNode emb : embeddings) {
                JsonNode embeddingNode = emb.path("embedding");
                List<Float> vector = new ArrayList<>();
                for (JsonNode val : embeddingNode) {
                    vector.add(val.floatValue());
                }

                EmbeddingResponse.Embedding embedding = EmbeddingResponse.Embedding.builder()
                        .embedding(vector)
                        .index(emb.path("text_index").asInt())
                        .object("embedding")
                        .build();
                embeddingList.add(embedding);
            }
        }

        return EmbeddingResponse.builder()
                .embeddings(embeddingList)
                .usage(EmbeddingResponse.Usage.builder()
                        .totalTokens(root.path("usage").path("total_tokens").asInt())
                        .build())
                .build();
    }

}