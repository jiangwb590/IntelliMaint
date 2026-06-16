package com.llmops.ai.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.ai.config.AIModelConfig;
import com.llmops.ai.dto.*;
import com.llmops.ai.service.LLMService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;

import jakarta.annotation.PostConstruct;
import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Ollama 本地模型实现
 * 支持 Llama、Qwen、Mistral 等开源模型本地部署
 */
@Slf4j
@Service("ollamaLLMService")
@ConditionalOnProperty(name = "ai.ollama.enabled", havingValue = "true")
public class OllamaLLMService implements LLMService {

    @Autowired
    private AIModelConfig config;

    @Autowired
    private ObjectMapper objectMapper;

    private WebClient webClient;

    private static final String DEFAULT_BASE_URL = "http://localhost:11434";
    private static final Duration TIMEOUT = Duration.ofSeconds(300); // Ollama 可能需要更长时间

    @PostConstruct
    public void init() {
        String baseUrl = config.getOllama().getBaseUrl();
        if (baseUrl == null || baseUrl.isEmpty()) {
            baseUrl = DEFAULT_BASE_URL;
        }
        
        this.webClient = WebClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("Content-Type", "application/json")
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(10 * 1024 * 1024))
                .build();
        
        log.info("[Ollama] 初始化完成, baseUrl={}", baseUrl);
    }

    @Override
    public String getProvider() {
        return "ollama";
    }

    @Override
    public ChatResponse chat(ChatRequest request) {
        log.debug("[Ollama] 非流式对话请求: model={}", request.getModel());
        
        try {
            Map<String, Object> requestBody = buildChatRequestBody(request, false);
            
            String responseBody = webClient.post()
                    .uri("/api/chat")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(TIMEOUT)
                    .block();
            
            return parseChatResponse(responseBody);
        } catch (Exception e) {
            log.error("[Ollama] 对话请求失败: {}", e.getMessage(), e);
            throw new RuntimeException("Ollama 对话请求失败: " + e.getMessage(), e);
        }
    }

    @Override
    public Flux<String> chatStream(ChatRequest request) {
        log.debug("[Ollama] 流式对话请求: model={}", request.getModel());
        
        try {
            Map<String, Object> requestBody = buildChatRequestBody(request, true);
            
            return webClient.post()
                    .uri("/api/chat")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToFlux(String.class)
                    .timeout(TIMEOUT)
                    .filter(line -> line != null && !line.isEmpty())
                    .flatMap(this::parseStreamChunk)
                    .doOnError(e -> log.error("[Ollama] 流式对话失败: {}", e.getMessage()))
                    .doOnComplete(() -> log.debug("[Ollama] 流式对话完成"));
        } catch (Exception e) {
            log.error("[Ollama] 流式对话请求失败: {}", e.getMessage(), e);
            return Flux.error(e);
        }
    }

    @Override
    public EmbeddingResponse embed(EmbeddingRequest request) {
        log.debug("[Ollama] 向量化请求: model={}, inputCount={}", request.getModel(), request.getInputs().size());
        
        try {
            // Ollama 的向量化 API 每次只能处理一个输入
            List<EmbeddingResponse.Embedding> embeddings = new ArrayList<>();
            int totalPromptTokens = 0;
            
            String model = request.getModel() != null ? request.getModel() : "nomic-embed-text";
            
            for (int i = 0; i < request.getInputs().size(); i++) {
                String input = request.getInputs().get(i);
                
                Map<String, Object> requestBody = new HashMap<>();
                requestBody.put("model", model);
                requestBody.put("prompt", input);
                
                String responseBody = webClient.post()
                        .uri("/api/embeddings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(requestBody)
                        .retrieve()
                        .bodyToMono(String.class)
                        .timeout(TIMEOUT)
                        .block();
                
                EmbeddingResult result = parseEmbeddingResult(responseBody);
                if (result != null) {
                    embeddings.add(EmbeddingResponse.Embedding.builder()
                            .index(i)
                            .object("embedding")
                            .embedding(result.embedding)
                            .build());
                    totalPromptTokens += input.length() / 4; // 估算
                }
            }
            
            return EmbeddingResponse.builder()
                    .id(UUID.randomUUID().toString())
                    .model(model)
                    .embeddings(embeddings)
                    .usage(EmbeddingResponse.Usage.builder()
                            .promptTokens(totalPromptTokens)
                            .totalTokens(totalPromptTokens)
                            .build())
                    .build();
        } catch (Exception e) {
            log.error("[Ollama] 向量化请求失败: {}", e.getMessage(), e);
            throw new RuntimeException("Ollama 向量化请求失败: " + e.getMessage(), e);
        }
    }

    @Override
    public ModelInfo getModelInfo() {
        return ModelInfo.builder()
                .provider("ollama")
                .providerName("Ollama")
                .available(validateConfig())
                .models(List.of(
                        ModelInfo.Model.builder()
                                .id("llama2")
                                .name("Llama 2")
                                .description("Meta开源的大模型")
                                .maxContextLength(4096)
                                .supportStreaming(true)
                                .supportEmbedding(false)
                                .build(),
                        ModelInfo.Model.builder()
                                .id("llama3")
                                .name("Llama 3")
                                .description("Meta最新开源的大模型")
                                .maxContextLength(8192)
                                .supportStreaming(true)
                                .supportEmbedding(false)
                                .build(),
                        ModelInfo.Model.builder()
                                .id("qwen2")
                                .name("Qwen 2")
                                .description("阿里巴巴开源的大模型")
                                .maxContextLength(32768)
                                .supportStreaming(true)
                                .supportEmbedding(false)
                                .build(),
                        ModelInfo.Model.builder()
                                .id("mistral")
                                .name("Mistral")
                                .description("Mistral AI开源的模型")
                                .maxContextLength(8192)
                                .supportStreaming(true)
                                .supportEmbedding(false)
                                .build(),
                        ModelInfo.Model.builder()
                                .id("deepseek-coder")
                                .name("DeepSeek Coder")
                                .description("DeepSeek代码生成模型")
                                .maxContextLength(16384)
                                .supportStreaming(true)
                                .supportEmbedding(false)
                                .build(),
                        ModelInfo.Model.builder()
                                .id("nomic-embed-text")
                                .name("Nomic Embed Text")
                                .description("文本向量化模型")
                                .maxContextLength(8192)
                                .supportStreaming(false)
                                .supportEmbedding(true)
                                .build(),
                        ModelInfo.Model.builder()
                                .id("mxbai-embed-large")
                                .name("Mxbai Embed Large")
                                .description("高质量文本向量化模型")
                                .maxContextLength(512)
                                .supportStreaming(false)
                                .supportEmbedding(true)
                                .build()
                ))
                .build();
    }

    @Override
    public boolean validateConfig() {
        return config.getOllama() != null &&
               config.getOllama().getBaseUrl() != null &&
               !config.getOllama().getBaseUrl().isEmpty();
    }

    /**
     * 构建对话请求体
     */
    private Map<String, Object> buildChatRequestBody(ChatRequest request, boolean stream) {
        Map<String, Object> body = new HashMap<>();
        body.put("model", request.getModel() != null ? request.getModel() : "llama2");
        body.put("stream", stream);
        
        // 转换消息格式 (Ollama 格式)
        List<Map<String, Object>> messages = request.getMessages().stream()
                .map(msg -> {
                    Map<String, Object> msgMap = new HashMap<>();
                    msgMap.put("role", msg.getRole());
                    msgMap.put("content", msg.getContent());
                    return msgMap;
                })
                .collect(Collectors.toList());
        body.put("messages", messages);
        
        // Ollama 特有的选项格式
        Map<String, Object> options = new HashMap<>();
        if (request.getTemperature() != null) {
            options.put("temperature", request.getTemperature());
        }
        if (request.getMaxTokens() != null) {
            options.put("num_predict", request.getMaxTokens());
        }
        if (!options.isEmpty()) {
            body.put("options", options);
        }
        
        // 添加额外参数
        if (request.getExtraParams() != null) {
            body.putAll(request.getExtraParams());
        }
        
        return body;
    }

    /**
     * 解析非流式响应
     */
    private ChatResponse parseChatResponse(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            
            String content = root.path("message").path("content").asText();
            String role = root.path("message").path("role").asText("assistant");
            String doneReason = root.path("done_reason").asText("stop");
            
            ChatResponse.Message message = ChatResponse.Message.builder()
                    .role(role)
                    .content(content)
                    .build();
            
            ChatResponse.Choice choice = ChatResponse.Choice.builder()
                    .index(0)
                    .message(message)
                    .finishReason(doneReason)
                    .build();
            
            // Token 使用情况
            JsonNode evalCount = root.path("eval_count");
            JsonNode promptEvalCount = root.path("prompt_eval_count");
            
            ChatResponse.Usage usage = ChatResponse.Usage.builder()
                    .promptTokens(promptEvalCount.isNumber() ? promptEvalCount.asInt() : 0)
                    .completionTokens(evalCount.isNumber() ? evalCount.asInt() : 0)
                    .totalTokens((promptEvalCount.isNumber() ? promptEvalCount.asInt() : 0) + 
                                (evalCount.isNumber() ? evalCount.asInt() : 0))
                    .build();
            
            return ChatResponse.builder()
                    .id(UUID.randomUUID().toString())
                    .model(root.path("model").asText())
                    .choices(List.of(choice))
                    .usage(usage)
                    .created(System.currentTimeMillis() / 1000)
                    .build();
        } catch (Exception e) {
            log.error("[Ollama] 解析响应失败: {}", e.getMessage(), e);
            throw new RuntimeException("解析 Ollama 响应失败: " + e.getMessage(), e);
        }
    }

    /**
     * 解析流式响应块
     */
    private Flux<String> parseStreamChunk(String line) {
        try {
            JsonNode root = objectMapper.readTree(line);
            
            String content = root.path("message").path("content").asText(null);
            boolean done = root.path("done").asBoolean(false);
            
            if (content != null && !content.isEmpty()) {
                return Flux.just(content);
            }
            
            return Flux.empty();
        } catch (Exception e) {
            log.debug("[Ollama] 解析流式块失败: {}, line: {}", e.getMessage(), line);
            return Flux.empty();
        }
    }

    /**
     * 解析向量化结果
     */
    private EmbeddingResult parseEmbeddingResult(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            
            JsonNode embeddingNode = root.path("embedding");
            if (!embeddingNode.isArray()) {
                return null;
            }
            
            List<Float> embedding = new ArrayList<>();
            for (JsonNode v : embeddingNode) {
                embedding.add((float) v.asDouble());
            }
            
            return new EmbeddingResult(embedding);
        } catch (Exception e) {
            log.error("[Ollama] 解析向量化响应失败: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * 向量化结果内部类
     */
    private static class EmbeddingResult {
        final List<Float> embedding;
        
        EmbeddingResult(List<Float> embedding) {
            this.embedding = embedding;
        }
    }
}
