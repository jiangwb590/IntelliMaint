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
 * OpenAI 实现
 * 支持 GPT-4、GPT-3.5 等模型
 */
@Slf4j
@Service("openaiLLMService")
@ConditionalOnProperty(name = "ai.openai.enabled", havingValue = "true")
public class OpenAILLMService implements LLMService {

    @Autowired
    private AIModelConfig config;

    @Autowired
    private ObjectMapper objectMapper;

    private WebClient webClient;

    private static final String DEFAULT_BASE_URL = "https://api.openai.com/v1";
    private static final Duration TIMEOUT = Duration.ofSeconds(120);

    @PostConstruct
    public void init() {
        String baseUrl = config.getOpenai().getBaseUrl();
        if (baseUrl == null || baseUrl.isEmpty()) {
            baseUrl = DEFAULT_BASE_URL;
        }
        
        this.webClient = WebClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("Authorization", "Bearer " + config.getOpenai().getApiKey())
                .defaultHeader("Content-Type", "application/json")
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(10 * 1024 * 1024))
                .build();
        
        log.info("[OpenAI] 初始化完成, baseUrl={}", baseUrl);
    }

    @Override
    public String getProvider() {
        return "openai";
    }

    @Override
    public ChatResponse chat(ChatRequest request) {
        log.debug("[OpenAI] 非流式对话请求: model={}", request.getModel());
        
        try {
            Map<String, Object> requestBody = buildChatRequestBody(request, false);
            
            String responseBody = webClient.post()
                    .uri("/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(TIMEOUT)
                    .block();
            
            return parseChatResponse(responseBody);
        } catch (Exception e) {
            log.error("[OpenAI] 对话请求失败: {}", e.getMessage(), e);
            throw new RuntimeException("OpenAI 对话请求失败: " + e.getMessage(), e);
        }
    }

    @Override
    public Flux<String> chatStream(ChatRequest request) {
        log.debug("[OpenAI] 流式对话请求: model={}", request.getModel());
        
        try {
            Map<String, Object> requestBody = buildChatRequestBody(request, true);
            
            return webClient.post()
                    .uri("/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToFlux(String.class)
                    .timeout(TIMEOUT)
                    .filter(line -> line != null && !line.isEmpty())
                    .flatMap(this::parseStreamChunk)
                    .doOnError(e -> log.error("[OpenAI] 流式对话失败: {}", e.getMessage()))
                    .doOnComplete(() -> log.debug("[OpenAI] 流式对话完成"));
        } catch (Exception e) {
            log.error("[OpenAI] 流式对话请求失败: {}", e.getMessage(), e);
            return Flux.error(e);
        }
    }

    @Override
    public EmbeddingResponse embed(EmbeddingRequest request) {
        log.debug("[OpenAI] 向量化请求: model={}, inputCount={}", request.getModel(), request.getInputs().size());
        
        try {
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", request.getModel() != null ? request.getModel() : "text-embedding-ada-002");
            requestBody.put("input", request.getInputs().size() == 1 ? request.getInputs().get(0) : request.getInputs());
            if (request.getEncodingFormat() != null) {
                requestBody.put("encoding_format", request.getEncodingFormat());
            }
            
            String responseBody = webClient.post()
                    .uri("/embeddings")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(TIMEOUT)
                    .block();
            
            return parseEmbeddingResponse(responseBody);
        } catch (Exception e) {
            log.error("[OpenAI] 向量化请求失败: {}", e.getMessage(), e);
            throw new RuntimeException("OpenAI 向量化请求失败: " + e.getMessage(), e);
        }
    }

    @Override
    public ModelInfo getModelInfo() {
        return ModelInfo.builder()
                .provider("openai")
                .providerName("OpenAI")
                .available(validateConfig())
                .models(List.of(
                        ModelInfo.Model.builder()
                                .id("gpt-4")
                                .name("GPT-4")
                                .description("最强大的GPT模型")
                                .maxContextLength(8192)
                                .supportStreaming(true)
                                .supportEmbedding(false)
                                .build(),
                        ModelInfo.Model.builder()
                                .id("gpt-4-turbo")
                                .name("GPT-4 Turbo")
                                .description("GPT-4的快速版本")
                                .maxContextLength(128000)
                                .supportStreaming(true)
                                .supportEmbedding(false)
                                .build(),
                        ModelInfo.Model.builder()
                                .id("gpt-3.5-turbo")
                                .name("GPT-3.5 Turbo")
                                .description("快速、经济的模型")
                                .maxContextLength(16384)
                                .supportStreaming(true)
                                .supportEmbedding(false)
                                .build(),
                        ModelInfo.Model.builder()
                                .id("text-embedding-ada-002")
                                .name("Text Embedding Ada 002")
                                .description("文本向量化模型")
                                .maxContextLength(8191)
                                .supportStreaming(false)
                                .supportEmbedding(true)
                                .build(),
                        ModelInfo.Model.builder()
                                .id("text-embedding-3-small")
                                .name("Text Embedding 3 Small")
                                .description("新一代小尺寸向量化模型")
                                .maxContextLength(8191)
                                .supportStreaming(false)
                                .supportEmbedding(true)
                                .build(),
                        ModelInfo.Model.builder()
                                .id("text-embedding-3-large")
                                .name("Text Embedding 3 Large")
                                .description("新一代大尺寸向量化模型")
                                .maxContextLength(8191)
                                .supportStreaming(false)
                                .supportEmbedding(true)
                                .build()
                ))
                .build();
    }

    @Override
    public boolean validateConfig() {
        return config.getOpenai() != null &&
               config.getOpenai().getApiKey() != null &&
               !config.getOpenai().getApiKey().isEmpty();
    }

    /**
     * 构建对话请求体
     */
    private Map<String, Object> buildChatRequestBody(ChatRequest request, boolean stream) {
        Map<String, Object> body = new HashMap<>();
        body.put("model", request.getModel() != null ? request.getModel() : "gpt-3.5-turbo");
        body.put("stream", stream);
        
        // 转换消息格式
        List<Map<String, Object>> messages = request.getMessages().stream()
                .map(msg -> {
                    Map<String, Object> msgMap = new HashMap<>();
                    msgMap.put("role", msg.getRole());
                    msgMap.put("content", msg.getContent());
                    return msgMap;
                })
                .collect(Collectors.toList());
        body.put("messages", messages);
        
        // 添加可选参数
        if (request.getTemperature() != null) {
            body.put("temperature", request.getTemperature());
        }
        if (request.getMaxTokens() != null) {
            body.put("max_tokens", request.getMaxTokens());
        }
        
        // 添加工具定义
        if (request.getTools() != null && !request.getTools().isEmpty()) {
            body.put("tools", request.getTools());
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
            
            List<ChatResponse.Choice> choices = new ArrayList<>();
            JsonNode choicesNode = root.path("choices");
            if (choicesNode.isArray()) {
                for (JsonNode choiceNode : choicesNode) {
                    JsonNode messageNode = choiceNode.path("message");
                    ChatResponse.Message message = ChatResponse.Message.builder()
                            .role(messageNode.path("role").asText())
                            .content(messageNode.path("content").asText())
                            .build();
                    
                    choices.add(ChatResponse.Choice.builder()
                            .index(choiceNode.path("index").asInt())
                            .message(message)
                            .finishReason(choiceNode.path("finish_reason").asText(null))
                            .build());
                }
            }
            
            JsonNode usageNode = root.path("usage");
            ChatResponse.Usage usage = ChatResponse.Usage.builder()
                    .promptTokens(usageNode.path("prompt_tokens").asInt(0))
                    .completionTokens(usageNode.path("completion_tokens").asInt(0))
                    .totalTokens(usageNode.path("total_tokens").asInt(0))
                    .build();
            
            return ChatResponse.builder()
                    .id(root.path("id").asText())
                    .model(root.path("model").asText())
                    .choices(choices)
                    .usage(usage)
                    .created(root.path("created").asLong())
                    .build();
        } catch (Exception e) {
            log.error("[OpenAI] 解析响应失败: {}", e.getMessage(), e);
            throw new RuntimeException("解析 OpenAI 响应失败: " + e.getMessage(), e);
        }
    }

    /**
     * 解析流式响应块
     */
    private Flux<String> parseStreamChunk(String line) {
        try {
            // SSE 格式: data: {...}
            if (line.startsWith("data: ")) {
                String data = line.substring(6).trim();
                
                // 结束标志
                if ("[DONE]".equals(data)) {
                    return Flux.empty();
                }
                
                JsonNode root = objectMapper.readTree(data);
                JsonNode choicesNode = root.path("choices");
                
                if (choicesNode.isArray() && choicesNode.size() > 0) {
                    JsonNode deltaNode = choicesNode.get(0).path("delta");
                    String content = deltaNode.path("content").asText(null);
                    
                    if (content != null && !content.isEmpty()) {
                        return Flux.just(content);
                    }
                }
            }
            return Flux.empty();
        } catch (Exception e) {
            log.debug("[OpenAI] 解析流式块失败: {}, line: {}", e.getMessage(), line);
            return Flux.empty();
        }
    }

    /**
     * 解析向量化响应
     */
    private EmbeddingResponse parseEmbeddingResponse(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            
            List<EmbeddingResponse.Embedding> embeddings = new ArrayList<>();
            JsonNode dataNode = root.path("data");
            if (dataNode.isArray()) {
                for (JsonNode embNode : dataNode) {
                    List<Float> embedding = new ArrayList<>();
                    JsonNode vectorNode = embNode.path("embedding");
                    if (vectorNode.isArray()) {
                        for (JsonNode v : vectorNode) {
                            embedding.add((float) v.asDouble());
                        }
                    }
                    
                    embeddings.add(EmbeddingResponse.Embedding.builder()
                            .index(embNode.path("index").asInt())
                            .object(embNode.path("object").asText())
                            .embedding(embedding)
                            .build());
                }
            }
            
            JsonNode usageNode = root.path("usage");
            EmbeddingResponse.Usage usage = EmbeddingResponse.Usage.builder()
                    .promptTokens(usageNode.path("prompt_tokens").asInt(0))
                    .totalTokens(usageNode.path("total_tokens").asInt(0))
                    .build();
            
            return EmbeddingResponse.builder()
                    .id(root.path("id").asText())
                    .model(root.path("model").asText())
                    .embeddings(embeddings)
                    .usage(usage)
                    .build();
        } catch (Exception e) {
            log.error("[OpenAI] 解析向量化响应失败: {}", e.getMessage(), e);
            throw new RuntimeException("解析 OpenAI 向量化响应失败: " + e.getMessage(), e);
        }
    }
}
