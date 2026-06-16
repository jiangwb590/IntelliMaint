package com.llmops.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.ai.dto.ChatRequest;
import com.llmops.ai.dto.ChatResponse;
import com.llmops.ai.dto.EmbeddingRequest;
import com.llmops.ai.dto.EmbeddingResponse;
import com.llmops.ai.dto.ModelInfo;
import com.llmops.ai.entity.LlmConfig;
import com.llmops.ai.repository.LlmConfigRepository;
import com.llmops.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 动态 LLM 服务选择器
 * 根据工作空间配置动态选择 LLM 提供商
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DynamicLLMService {

    private final LlmConfigRepository llmConfigRepository;
    private final LlmConfigService llmConfigService;
    private final ObjectMapper objectMapper;

    private static final Duration TIMEOUT = Duration.ofSeconds(120);

    /**
     * 根据工作空间动态对话
     */
    public ChatResponse chat(UUID workspaceId, ChatRequest request) {
        LLMService service = getService(workspaceId, request.getModel());
        return service.chat(request);
    }

    /**
     * 根据工作空间动态流式对话
     */
    public Flux<String> chatStream(UUID workspaceId, ChatRequest request) {
        try {
            LLMService service = getService(workspaceId, request.getModel());
            return service.chatStream(request);
        } catch (BusinessException e) {
            log.warn("流式对话业务异常: {}", e.getMessage());
            return Flux.just("[ERROR] " + e.getMessage());
        }
    }

    /**
     * 根据工作空间动态向量化
     */
    public EmbeddingResponse embed(UUID workspaceId, EmbeddingRequest request) {
        LLMService service = getService(workspaceId, request.getModel());
        return service.embed(request);
    }

    /**
     * 获取 LLM 服务
     */
    private LLMService getService(UUID workspaceId, String model) {
        if (workspaceId == null) {
            throw new BusinessException("请先配置工作空间的 LLM 提供商（设置 -> 模型配置）");
        }

        LlmConfig config = llmConfigRepository.findByWorkspaceIdAndIsDefaultTrue(workspaceId).orElse(null);
        
        if (config == null) {
            List<LlmConfig> configs = llmConfigRepository.findByWorkspaceIdAndEnabledTrueOrderByIsDefaultDesc(workspaceId);
            if (!configs.isEmpty()) {
                config = configs.get(0);
            }
        }

        if (config == null) {
            throw new BusinessException("当前工作空间未配置 LLM 提供商，请前往「设置 -> 模型配置」添加您的 API Key");
        }

        log.debug("使用工作空间 {} 的 LLM 配置: provider={}, model={}", 
                workspaceId, config.getProvider(), config.getDefaultModel());

        return createDynamicService(config);
    }

    private LLMService createDynamicService(LlmConfig config) {
        String provider = config.getProvider().toLowerCase();
        
        return switch (provider) {
            case "dashscope" -> new DynamicDashScopeService(
                    llmConfigService.getDecryptedApiKey(config),
                    config.getBaseUrl() != null ? config.getBaseUrl() : "https://dashscope.aliyuncs.com",
                    config.getDefaultModel(),
                    objectMapper
            );
            case "openai" -> new DynamicOpenAIService(
                    llmConfigService.getDecryptedApiKey(config),
                    config.getBaseUrl() != null ? config.getBaseUrl() : "https://api.openai.com/v1",
                    config.getDefaultModel() != null ? config.getDefaultModel() : "gpt-4o",
                    objectMapper
            );
            case "ollama" -> new DynamicOllamaService(
                    config.getBaseUrl() != null ? config.getBaseUrl() : "http://localhost:11434",
                    config.getDefaultModel() != null ? config.getDefaultModel() : "llama3.1",
                    objectMapper
            );
            case "azure" -> new DynamicAzureOpenAIService(
                    llmConfigService.getDecryptedApiKey(config),
                    config.getBaseUrl(),
                    config.getDefaultModel() != null ? config.getDefaultModel() : "gpt-4o",
                    objectMapper
            );
            default -> throw new BusinessException("不支持的 LLM 提供商: " + provider);
        };
    }

    // ============ 动态 DashScope 服务 ============

    private static class DynamicDashScopeService implements LLMService {
        private final String apiKey;
        private final String baseUrl;
        private final String defaultModel;
        private final WebClient webClient;
        private final WebClient openAiCompatibleClient;
        private final ObjectMapper objectMapper;

        DynamicDashScopeService(String apiKey, String baseUrl, String defaultModel, ObjectMapper objectMapper) {
            this.apiKey = apiKey;
            this.baseUrl = baseUrl;
            this.defaultModel = defaultModel != null ? defaultModel : "qwen-max";
            this.objectMapper = objectMapper;
            this.webClient = WebClient.builder()
                    .baseUrl(baseUrl + "/api/v1")
                    .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(10 * 1024 * 1024))
                    .build();
            // OpenAI 兼容模式客户端（用于工具调用）
            this.openAiCompatibleClient = WebClient.builder()
                    .baseUrl(baseUrl + "/compatible-mode/v1")
                    .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(10 * 1024 * 1024))
                    .build();
        }

        @Override
        public String getProvider() {
            return "dashscope";
        }

        @Override
        public ChatResponse chat(ChatRequest request) {
            try {
                // 如果有工具定义，使用 OpenAI 兼容模式
                boolean useOpenAiMode = request.getTools() != null && !request.getTools().isEmpty();
                
                if (useOpenAiMode) {
                    return chatWithOpenAiCompatible(request);
                }
                
                Map<String, Object> requestBody = buildChatRequestBody(request, false);
                
                // 打印完整请求体用于调试
                log.info("DynamicDashScope 发送请求: {}", objectMapper.writeValueAsString(requestBody));
                
                String response = webClient.post()
                        .uri("/services/aigc/text-generation/generation")
                        .header("Authorization", "Bearer " + apiKey)
                        .bodyValue(requestBody)
                        .retrieve()
                        .bodyToMono(String.class)
                        .block(TIMEOUT);

                log.info("DynamicDashScope 响应: {}", response);
                return parseChatResponse(response);
            } catch (BusinessException e) {
                throw e;
            } catch (Exception e) {
                log.error("DashScope 对话调用失败", e);
                throw new BusinessException("AI对话调用失败: " + e.getMessage());
            }
        }
        
        /**
         * 使用 OpenAI 兼容模式进行工具调用
         */
        private ChatResponse chatWithOpenAiCompatible(ChatRequest request) {
            try {
                Map<String, Object> requestBody = buildOpenAiCompatibleRequestBody(request);
                
                log.info("DashScope OpenAI 兼容模式请求: {}", objectMapper.writeValueAsString(requestBody));
                
                String response = openAiCompatibleClient.post()
                        .uri("/chat/completions")
                        .header("Authorization", "Bearer " + apiKey)
                        .bodyValue(requestBody)
                        .retrieve()
                        .bodyToMono(String.class)
                        .block(TIMEOUT);

                log.info("DashScope OpenAI 兼容模式响应: {}", response);
                return parseOpenAiCompatibleResponse(response);
            } catch (BusinessException e) {
                throw e;
            } catch (Exception e) {
                log.error("DashScope OpenAI 兼容模式调用失败", e);
                throw new BusinessException("AI工具调用失败: " + e.getMessage());
            }
        }
        
        /**
         * 构建 OpenAI 兼容模式请求体
         */
        private Map<String, Object> buildOpenAiCompatibleRequestBody(ChatRequest request) {
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", request.getModel() != null ? request.getModel() : defaultModel);
            
            // OpenAI 兼容模式使用扁平的 messages 格式
            List<Map<String, Object>> messages = new ArrayList<>();
            if (request.getMessages() != null) {
                for (ChatRequest.Message msg : request.getMessages()) {
                    Map<String, Object> messageMap = new HashMap<>();
                    messageMap.put("role", msg.getRole());
                    if (msg.getContent() != null) {
                        messageMap.put("content", msg.getContent());
                    }
                    if (msg.getToolCalls() != null) {
                        messageMap.put("tool_calls", msg.getToolCalls());
                    }
                    if (msg.getToolCallId() != null) {
                        messageMap.put("tool_call_id", msg.getToolCallId());
                    }
                    messages.add(messageMap);
                }
            }
            requestBody.put("messages", messages);
            
            if (request.getTemperature() != null) {
                requestBody.put("temperature", request.getTemperature());
            }
            if (request.getMaxTokens() != null) {
                requestBody.put("max_tokens", request.getMaxTokens());
            }
            
            // 添加工具定义
            if (request.getTools() != null && !request.getTools().isEmpty()) {
                requestBody.put("tools", request.getTools());
                log.info("OpenAI 兼容模式添加工具定义: {} 个", request.getTools().size());
            }
            
            return requestBody;
        }
        
        /**
         * 解析 OpenAI 兼容模式响应
         */
        private ChatResponse parseOpenAiCompatibleResponse(String response) throws Exception {
            JsonNode root = objectMapper.readTree(response);
            
            if (root.has("error")) {
                String errorMsg = root.path("error").path("message").asText();
                throw new BusinessException("OpenAI 兼容模式 API 错误: " + errorMsg);
            }
            
            JsonNode choices = root.path("choices");
            List<ChatResponse.Choice> choiceList = new ArrayList<>();

            if (choices.isArray()) {
                for (JsonNode choice : choices) {
                    JsonNode message = choice.path("message");
                    
                    ChatResponse.Message msg = ChatResponse.Message.builder()
                            .role(message.path("role").asText("assistant"))
                            .content(message.path("content").asText())
                            .build();
                    
                    // 处理工具调用
                    if (message.has("tool_calls")) {
                        msg = msg.toBuilder().toolCalls(message.path("tool_calls")).build();
                        log.info("OpenAI 兼容模式解析到工具调用");
                    }

                    choiceList.add(ChatResponse.Choice.builder()
                            .index(choice.path("index").asInt())
                            .message(msg)
                            .finishReason(choice.path("finish_reason").asText("stop"))
                            .build());
                }
            }

            JsonNode usage = root.path("usage");
            return ChatResponse.builder()
                    .id(root.path("id").asText())
                    .model(root.path("model").asText())
                    .choices(choiceList)
                    .usage(ChatResponse.Usage.builder()
                            .promptTokens(usage.path("prompt_tokens").asInt(0))
                            .completionTokens(usage.path("completion_tokens").asInt(0))
                            .totalTokens(usage.path("total_tokens").asInt(0))
                            .build())
                    .build();
        }

        @Override
        public Flux<String> chatStream(ChatRequest request) {
            log.info("DashScope 流式对话开始: model={}", request.getModel());
            
            try {
                Map<String, Object> requestBody = buildChatRequestBody(request, true);
                
                return webClient.post()
                        .uri("/services/aigc/text-generation/generation")
                        .header("Authorization", "Bearer " + apiKey)
                        .header("X-DashScope-SSE", "enable")
                        .bodyValue(requestBody)
                        .retrieve()
                        .bodyToFlux(String.class)
                        .retryWhen(reactor.util.retry.Retry.backoff(3, java.time.Duration.ofSeconds(1))
                                .maxBackoff(java.time.Duration.ofSeconds(10))
                                .filter(throwable -> {
                                    String errorMsg = throwable.getMessage();
                                    return errorMsg != null && (
                                            errorMsg.contains("Connection reset") ||
                                            errorMsg.contains("timeout") ||
                                            errorMsg.contains("SocketException")
                                    );
                                }))
                        .flatMap(this::parseStreamResponse)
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
                Map<String, Object> requestBody = new HashMap<>();
                requestBody.put("model", request.getModel() != null ? request.getModel() : "text-embedding-v2");

                Map<String, Object> input = new HashMap<>();
                input.put("texts", request.getInputs());
                requestBody.put("input", input);

                Map<String, Object> parameters = new HashMap<>();
                parameters.put("text_type", "document");
                requestBody.put("parameters", parameters);

                String response = webClient.post()
                        .uri("/services/embeddings/text-embedding/text-embedding")
                        .header("Authorization", "Bearer " + apiKey)
                        .bodyValue(requestBody)
                        .retrieve()
                        .bodyToMono(String.class)
                        .block(TIMEOUT);

                return parseEmbeddingResponse(response);
            } catch (Exception e) {
                log.error("DashScope 向量化调用失败", e);
                throw new BusinessException("向量化调用失败: " + e.getMessage());
            }
        }

        @Override
        public ModelInfo getModelInfo() {
            return ModelInfo.builder()
                    .provider("dashscope")
                    .providerName("阿里云 DashScope")
                    .available(validateConfig())
                    .build();
        }

        @Override
        public boolean validateConfig() {
            return apiKey != null && !apiKey.isEmpty();
        }

        private Map<String, Object> buildChatRequestBody(ChatRequest request, boolean stream) {
            Map<String, Object> requestBody = new HashMap<>();
            String model = request.getModel() != null ? request.getModel() : defaultModel;
            requestBody.put("model", model);

            Map<String, Object> input = new HashMap<>();
            List<Map<String, Object>> messages = new ArrayList<>();

            if (request.getMessages() != null) {
                for (ChatRequest.Message msg : request.getMessages()) {
                    Map<String, Object> messageMap = new HashMap<>();
                    messageMap.put("role", msg.getRole());
                    if (msg.getContent() != null) {
                        messageMap.put("content", msg.getContent());
                    }
                    if (msg.getToolCalls() != null) {
                        messageMap.put("tool_calls", msg.getToolCalls());
                    }
                    if (msg.getToolCallId() != null) {
                        messageMap.put("tool_call_id", msg.getToolCallId());
                    }
                    messages.add(messageMap);
                }
            }
            input.put("messages", messages);
            requestBody.put("input", input);

            Map<String, Object> parameters = new HashMap<>();
            if (request.getTemperature() != null) {
                parameters.put("temperature", request.getTemperature());
            }
            if (request.getMaxTokens() != null) {
                parameters.put("max_tokens", request.getMaxTokens());
            }
            parameters.put("repetition_penalty", 1.1);
            parameters.put("result_format", "message");
            if (stream) {
                parameters.put("incremental_output", true);
            }
            requestBody.put("parameters", parameters);

            if (request.getTools() != null && !request.getTools().isEmpty()) {
                requestBody.put("tools", request.getTools());
                log.info("DynamicDashScope 添加工具定义: {} 个", request.getTools().size());
            }

            return requestBody;
        }

        private ChatResponse parseChatResponse(String response) throws Exception {
            log.info("DynamicDashScope 解析响应: {}", response);
            JsonNode root = objectMapper.readTree(response);
            
            if (root.has("code") && root.has("message")) {
                String errorCode = root.path("code").asText();
                String errorMsg = root.path("message").asText();
                throw new BusinessException("DashScope API 错误: " + errorCode + " - " + errorMsg);
            }
            
            JsonNode output = root.path("output");
            JsonNode choices = output.path("choices");

            if (choices.isArray() && choices.size() > 0) {
                JsonNode firstChoice = choices.get(0);
                JsonNode message = firstChoice.path("message");
                String content = message.path("content").asText();
                String finishReason = firstChoice.path("finish_reason").asText("stop");
                
                // 处理工具调用响应
                JsonNode toolCalls = message.path("tool_calls");
                ChatResponse.Message.MessageBuilder messageBuilder = ChatResponse.Message.builder()
                        .role("assistant")
                        .content(content != null ? content : "");
                
                if (toolCalls != null && !toolCalls.isMissingNode() && toolCalls.isArray() && toolCalls.size() > 0) {
                    messageBuilder.toolCalls(toolCalls);
                    log.info("DynamicLLMService 解析到工具调用: {} 个工具", toolCalls.size());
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

            if (output.has("text")) {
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

            throw new BusinessException("无效的响应格式: " + response);
        }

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
                
                if (output.has("text")) {
                    String text = output.path("text").asText();
                    if (text != null && !text.isEmpty()) {
                        return Flux.just(text);
                    }
                }
                
                JsonNode choices = output.path("choices");
                if (choices.isArray() && choices.size() > 0) {
                    JsonNode choice = choices.get(0);
                    
                    JsonNode delta = choice.path("delta");
                    if (!delta.isMissingNode()) {
                        String content = delta.path("content").asText();
                        if (content != null && !content.isEmpty()) {
                            return Flux.just(content);
                        }
                    }
                    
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

    // ============ 动态 OpenAI 服务 ============

    private static class DynamicOpenAIService implements LLMService {
        private final String apiKey;
        private final String baseUrl;
        private final String defaultModel;
        private final WebClient webClient;
        private final ObjectMapper objectMapper;

        DynamicOpenAIService(String apiKey, String baseUrl, String defaultModel, ObjectMapper objectMapper) {
            this.apiKey = apiKey;
            this.baseUrl = baseUrl;
            this.defaultModel = defaultModel;
            this.objectMapper = objectMapper;
            this.webClient = WebClient.builder()
                    .baseUrl(baseUrl)
                    .defaultHeader("Authorization", "Bearer " + apiKey)
                    .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(10 * 1024 * 1024))
                    .build();
        }

        @Override
        public String getProvider() { return "openai"; }

        @Override
        public ChatResponse chat(ChatRequest request) {
            try {
                Map<String, Object> requestBody = buildChatRequestBody(request, false);
                
                String response = webClient.post()
                        .uri("/chat/completions")
                        .bodyValue(requestBody)
                        .retrieve()
                        .bodyToMono(String.class)
                        .block(TIMEOUT);

                return parseChatResponse(response);
            } catch (Exception e) {
                log.error("OpenAI 对话调用失败", e);
                throw new BusinessException("OpenAI 对话调用失败: " + e.getMessage());
            }
        }

        @Override
        public Flux<String> chatStream(ChatRequest request) {
            log.info("OpenAI 流式对话开始: model={}", request.getModel());
            
            try {
                Map<String, Object> requestBody = buildChatRequestBody(request, true);
                
                return webClient.post()
                        .uri("/chat/completions")
                        .bodyValue(requestBody)
                        .retrieve()
                        .bodyToFlux(String.class)
                        .flatMap(this::parseStreamResponse)
                        .onErrorResume(e -> {
                            log.error("OpenAI 流式对话调用失败", e);
                            return Flux.error(new RuntimeException("OpenAI 流式对话调用失败: " + e.getMessage(), e));
                        });
            } catch (Exception e) {
                log.error("OpenAI 流式对话调用失败", e);
                return Flux.error(new RuntimeException("OpenAI 流式对话调用失败: " + e.getMessage(), e));
            }
        }

        @Override
        public EmbeddingResponse embed(EmbeddingRequest request) {
            try {
                Map<String, Object> requestBody = new HashMap<>();
                requestBody.put("model", request.getModel() != null ? request.getModel() : "text-embedding-3-small");
                requestBody.put("input", request.getInputs());
                
                if (request.getDimensions() != null) {
                    requestBody.put("dimensions", request.getDimensions());
                }

                String response = webClient.post()
                        .uri("/embeddings")
                        .bodyValue(requestBody)
                        .retrieve()
                        .bodyToMono(String.class)
                        .block(TIMEOUT);

                return parseEmbeddingResponse(response);
            } catch (Exception e) {
                log.error("OpenAI 向量化调用失败", e);
                throw new BusinessException("OpenAI 向量化调用失败: " + e.getMessage());
            }
        }

        @Override
        public ModelInfo getModelInfo() {
            return ModelInfo.builder()
                    .provider("openai")
                    .providerName("OpenAI")
                    .available(validateConfig())
                    .build();
        }

        @Override
        public boolean validateConfig() { 
            return apiKey != null && !apiKey.isEmpty(); 
        }

        private Map<String, Object> buildChatRequestBody(ChatRequest request, boolean stream) {
            Map<String, Object> requestBody = new HashMap<>();
            String model = request.getModel() != null ? request.getModel() : defaultModel;
            requestBody.put("model", model);

            List<Map<String, Object>> messages = new ArrayList<>();
            if (request.getMessages() != null) {
                for (ChatRequest.Message msg : request.getMessages()) {
                    Map<String, Object> messageMap = new HashMap<>();
                    messageMap.put("role", msg.getRole());
                    messageMap.put("content", msg.getContent());
                    if (msg.getName() != null) {
                        messageMap.put("name", msg.getName());
                    }
                    if (msg.getToolCalls() != null) {
                        messageMap.put("tool_calls", msg.getToolCalls());
                    }
                    if (msg.getToolCallId() != null) {
                        messageMap.put("tool_call_id", msg.getToolCallId());
                    }
                    messages.add(messageMap);
                }
            }
            requestBody.put("messages", messages);

            if (request.getTemperature() != null) {
                requestBody.put("temperature", request.getTemperature());
            }
            if (request.getMaxTokens() != null) {
                requestBody.put("max_tokens", request.getMaxTokens());
            }
            if (request.getTopP() != null) {
                requestBody.put("top_p", request.getTopP());
            }
            if (request.getStop() != null) {
                requestBody.put("stop", request.getStop());
            }
            if (request.getFrequencyPenalty() != null) {
                requestBody.put("frequency_penalty", request.getFrequencyPenalty());
            }
            if (request.getPresencePenalty() != null) {
                requestBody.put("presence_penalty", request.getPresencePenalty());
            }

            requestBody.put("stream", stream);

            if (request.getTools() != null && !request.getTools().isEmpty()) {
                requestBody.put("tools", request.getTools());
                if (request.getToolChoice() != null) {
                    requestBody.put("tool_choice", request.getToolChoice());
                }
            }

            return requestBody;
        }

        private ChatResponse parseChatResponse(String response) throws Exception {
            JsonNode root = objectMapper.readTree(response);
            
            if (root.has("error")) {
                String errorMsg = root.path("error").path("message").asText();
                throw new BusinessException("OpenAI API 错误: " + errorMsg);
            }
            
            JsonNode choices = root.path("choices");
            List<ChatResponse.Choice> choiceList = new ArrayList<>();

            if (choices.isArray()) {
                for (JsonNode choice : choices) {
                    JsonNode message = choice.path("message");
                    
                    ChatResponse.Message msg = ChatResponse.Message.builder()
                            .role(message.path("role").asText("assistant"))
                            .content(message.path("content").asText())
                            .build();
                    
                    if (message.has("tool_calls")) {
                        msg = msg.toBuilder().toolCalls(message.path("tool_calls")).build();
                    }

                    choiceList.add(ChatResponse.Choice.builder()
                            .index(choice.path("index").asInt())
                            .message(msg)
                            .finishReason(choice.path("finish_reason").asText("stop"))
                            .build());
                }
            }

            JsonNode usage = root.path("usage");
            ChatResponse.Usage usageInfo = ChatResponse.Usage.builder()
                    .promptTokens(usage.path("prompt_tokens").asInt(0))
                    .completionTokens(usage.path("completion_tokens").asInt(0))
                    .totalTokens(usage.path("total_tokens").asInt(0))
                    .build();

            return ChatResponse.builder()
                    .id(root.path("id").asText())
                    .model(root.path("model").asText())
                    .choices(choiceList)
                    .usage(usageInfo)
                    .build();
        }

        private Flux<String> parseStreamResponse(String line) {
            try {
                if (line.startsWith("data:")) {
                    line = line.substring(5).trim();
                }

                if (line.isEmpty() || line.equals("[DONE]")) {
                    return Flux.empty();
                }

                JsonNode root = objectMapper.readTree(line);
                
                if (root.has("error")) {
                    String errorMsg = root.path("error").path("message").asText();
                    return Flux.error(new RuntimeException("OpenAI API 错误: " + errorMsg));
                }
                
                JsonNode choices = root.path("choices");
                if (choices.isArray() && choices.size() > 0) {
                    JsonNode choice = choices.get(0);
                    JsonNode delta = choice.path("delta");
                    
                    if (!delta.isMissingNode() && delta.has("content")) {
                        String content = delta.path("content").asText();
                        if (content != null && !content.isEmpty()) {
                            return Flux.just(content);
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("解析 OpenAI 流式响应失败: {}", line, e);
            }
            return Flux.empty();
        }

        private EmbeddingResponse parseEmbeddingResponse(String response) throws Exception {
            JsonNode root = objectMapper.readTree(response);
            
            if (root.has("error")) {
                String errorMsg = root.path("error").path("message").asText();
                throw new BusinessException("OpenAI API 错误: " + errorMsg);
            }
            
            JsonNode dataArray = root.path("data");
            List<EmbeddingResponse.Embedding> embeddingList = new ArrayList<>();

            if (dataArray.isArray()) {
                for (JsonNode item : dataArray) {
                    List<Float> vector = new ArrayList<>();
                    JsonNode embeddingNode = item.path("embedding");
                    for (JsonNode val : embeddingNode) {
                        vector.add(val.floatValue());
                    }

                    embeddingList.add(EmbeddingResponse.Embedding.builder()
                            .embedding(vector)
                            .index(item.path("index").asInt())
                            .object(item.path("object").asText("embedding"))
                            .build());
                }
            }

            JsonNode usage = root.path("usage");
            return EmbeddingResponse.builder()
                    .embeddings(embeddingList)
                    .usage(EmbeddingResponse.Usage.builder()
                            .promptTokens(usage.path("prompt_tokens").asInt())
                            .totalTokens(usage.path("total_tokens").asInt())
                            .build())
                    .build();
        }
    }

    // ============ 动态 Ollama 服务 ============

    private static class DynamicOllamaService implements LLMService {
        private final String baseUrl;
        private final String defaultModel;
        private final WebClient webClient;
        private final ObjectMapper objectMapper;

        DynamicOllamaService(String baseUrl, String defaultModel, ObjectMapper objectMapper) {
            this.baseUrl = baseUrl;
            this.defaultModel = defaultModel;
            this.objectMapper = objectMapper;
            this.webClient = WebClient.builder()
                    .baseUrl(baseUrl)
                    .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(10 * 1024 * 1024))
                    .build();
        }

        @Override
        public String getProvider() { return "ollama"; }

        @Override
        public ChatResponse chat(ChatRequest request) {
            try {
                Map<String, Object> requestBody = buildChatRequestBody(request, false);
                
                String response = webClient.post()
                        .uri("/api/chat")
                        .bodyValue(requestBody)
                        .retrieve()
                        .bodyToMono(String.class)
                        .block(TIMEOUT);

                return parseChatResponse(response);
            } catch (Exception e) {
                log.error("Ollama 对话调用失败", e);
                throw new BusinessException("Ollama 对话调用失败: " + e.getMessage());
            }
        }

        @Override
        public Flux<String> chatStream(ChatRequest request) {
            log.info("Ollama 流式对话开始: model={}", request.getModel());
            
            try {
                Map<String, Object> requestBody = buildChatRequestBody(request, true);
                
                return webClient.post()
                        .uri("/api/chat")
                        .bodyValue(requestBody)
                        .retrieve()
                        .bodyToFlux(String.class)
                        .flatMap(this::parseStreamResponse)
                        .onErrorResume(e -> {
                            log.error("Ollama 流式对话调用失败", e);
                            return Flux.error(new RuntimeException("Ollama 流式对话调用失败: " + e.getMessage(), e));
                        });
            } catch (Exception e) {
                log.error("Ollama 流式对话调用失败", e);
                return Flux.error(new RuntimeException("Ollama 流式对话调用失败: " + e.getMessage(), e));
            }
        }

        @Override
        public EmbeddingResponse embed(EmbeddingRequest request) {
            try {
                Map<String, Object> requestBody = new HashMap<>();
                String model = request.getModel() != null ? request.getModel() : "nomic-embed-text";
                requestBody.put("model", model);
                requestBody.put("prompt", request.getInputs().isEmpty() ? "" : request.getInputs().get(0));
                
                // 如果有多个输入，使用 batch 接口
                if (request.getInputs().size() > 1) {
                    requestBody.put("batch", request.getInputs());
                }

                String response = webClient.post()
                        .uri("/api/embeddings")
                        .bodyValue(requestBody)
                        .retrieve()
                        .bodyToMono(String.class)
                        .block(TIMEOUT);

                return parseEmbeddingResponse(response, request.getInputs().size());
            } catch (Exception e) {
                log.error("Ollama 向量化调用失败", e);
                throw new BusinessException("Ollama 向量化调用失败: " + e.getMessage());
            }
        }

        @Override
        public ModelInfo getModelInfo() {
            return ModelInfo.builder()
                    .provider("ollama")
                    .providerName("Ollama (本地模型)")
                    .available(validateConfig())
                    .build();
        }

        @Override
        public boolean validateConfig() { 
            try {
                String response = webClient.get()
                        .uri("/api/tags")
                        .retrieve()
                        .bodyToMono(String.class)
                        .block(Duration.ofSeconds(5));
                return response != null;
            } catch (Exception e) {
                log.warn("Ollama 服务不可用: {}", e.getMessage());
                return false;
            }
        }

        private Map<String, Object> buildChatRequestBody(ChatRequest request, boolean stream) {
            Map<String, Object> requestBody = new HashMap<>();
            String model = request.getModel() != null ? request.getModel() : defaultModel;
            requestBody.put("model", model);
            requestBody.put("stream", stream);

            List<Map<String, Object>> messages = new ArrayList<>();
            if (request.getMessages() != null) {
                for (ChatRequest.Message msg : request.getMessages()) {
                    Map<String, Object> messageMap = new HashMap<>();
                    messageMap.put("role", msg.getRole());
                    messageMap.put("content", msg.getContent());
                    if (msg.getImages() != null) {
                        messageMap.put("images", msg.getImages());
                    }
                    messages.add(messageMap);
                }
            }
            requestBody.put("messages", messages);

            Map<String, Object> options = new HashMap<>();
            if (request.getTemperature() != null) {
                options.put("temperature", request.getTemperature());
            }
            if (request.getMaxTokens() != null) {
                options.put("num_predict", request.getMaxTokens());
            }
            if (request.getTopP() != null) {
                options.put("top_p", request.getTopP());
            }
            if (!options.isEmpty()) {
                requestBody.put("options", options);
            }

            if (request.getTools() != null && !request.getTools().isEmpty()) {
                requestBody.put("tools", request.getTools());
            }

            return requestBody;
        }

        private ChatResponse parseChatResponse(String response) throws Exception {
            JsonNode root = objectMapper.readTree(response);
            
            if (root.has("error")) {
                String errorMsg = root.path("error").asText();
                throw new BusinessException("Ollama API 错误: " + errorMsg);
            }
            
            JsonNode message = root.path("message");
            String content = message.path("content").asText();
            String role = message.path("role").asText("assistant");

            return ChatResponse.builder()
                    .id("ollama-" + System.currentTimeMillis())
                    .model(root.path("model").asText())
                    .choices(List.of(
                            ChatResponse.Choice.builder()
                                    .index(0)
                                    .message(ChatResponse.Message.builder()
                                            .role(role)
                                            .content(content)
                                            .build())
                                    .finishReason(root.path("done").asBoolean() ? "stop" : "length")
                                    .build()
                    ))
                    .build();
        }

        private Flux<String> parseStreamResponse(String line) {
            try {
                JsonNode root = objectMapper.readTree(line);
                
                if (root.has("error")) {
                    String errorMsg = root.path("error").asText();
                    return Flux.error(new RuntimeException("Ollama API 错误: " + errorMsg));
                }
                
                JsonNode message = root.path("message");
                String content = message.path("content").asText();
                
                if (content != null && !content.isEmpty()) {
                    return Flux.just(content);
                }
            } catch (Exception e) {
                log.warn("解析 Ollama 流式响应失败: {}", line, e);
            }
            return Flux.empty();
        }

        private EmbeddingResponse parseEmbeddingResponse(String response, int inputCount) throws Exception {
            JsonNode root = objectMapper.readTree(response);
            
            if (root.has("error")) {
                String errorMsg = root.path("error").asText();
                throw new BusinessException("Ollama API 错误: " + errorMsg);
            }
            
            JsonNode embeddingNode = root.path("embedding");
            List<Float> vector = new ArrayList<>();
            for (JsonNode val : embeddingNode) {
                vector.add(val.floatValue());
            }

            List<EmbeddingResponse.Embedding> embeddingList = new ArrayList<>();
            embeddingList.add(EmbeddingResponse.Embedding.builder()
                    .embedding(vector)
                    .index(0)
                    .object("embedding")
                    .build());

            return EmbeddingResponse.builder()
                    .embeddings(embeddingList)
                    .usage(EmbeddingResponse.Usage.builder()
                            .promptTokens(0)
                            .totalTokens(0)
                            .build())
                    .build();
        }
    }

    // ============ 动态 Azure OpenAI 服务 ============

    private static class DynamicAzureOpenAIService implements LLMService {
        private final String apiKey;
        private final String baseUrl;
        private final String defaultModel;
        private final WebClient webClient;
        private final ObjectMapper objectMapper;

        DynamicAzureOpenAIService(String apiKey, String baseUrl, String defaultModel, ObjectMapper objectMapper) {
            this.apiKey = apiKey;
            this.baseUrl = baseUrl;
            this.defaultModel = defaultModel;
            this.objectMapper = objectMapper;
            this.webClient = WebClient.builder()
                    .baseUrl(baseUrl)
                    .defaultHeader("api-key", apiKey)
                    .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(10 * 1024 * 1024))
                    .build();
        }

        @Override
        public String getProvider() { return "azure"; }

        @Override
        public ChatResponse chat(ChatRequest request) {
            try {
                Map<String, Object> requestBody = buildChatRequestBody(request, false);
                String deploymentId = request.getModel() != null ? request.getModel() : defaultModel;
                
                String response = webClient.post()
                        .uri(uriBuilder -> uriBuilder
                                .path("/deployments/{deploymentId}/chat/completions")
                                .queryParam("api-version", "2024-02-15-preview")
                                .build(deploymentId))
                        .bodyValue(requestBody)
                        .retrieve()
                        .bodyToMono(String.class)
                        .block(TIMEOUT);

                return parseChatResponse(response);
            } catch (Exception e) {
                log.error("Azure OpenAI 对话调用失败", e);
                throw new BusinessException("Azure OpenAI 对话调用失败: " + e.getMessage());
            }
        }

        @Override
        public Flux<String> chatStream(ChatRequest request) {
            log.info("Azure OpenAI 流式对话开始: model={}", request.getModel());
            
            try {
                Map<String, Object> requestBody = buildChatRequestBody(request, true);
                String deploymentId = request.getModel() != null ? request.getModel() : defaultModel;
                
                return webClient.post()
                        .uri(uriBuilder -> uriBuilder
                                .path("/deployments/{deploymentId}/chat/completions")
                                .queryParam("api-version", "2024-02-15-preview")
                                .build(deploymentId))
                        .bodyValue(requestBody)
                        .retrieve()
                        .bodyToFlux(String.class)
                        .flatMap(this::parseStreamResponse)
                        .onErrorResume(e -> {
                            log.error("Azure OpenAI 流式对话调用失败", e);
                            return Flux.error(new RuntimeException("Azure OpenAI 流式对话调用失败: " + e.getMessage(), e));
                        });
            } catch (Exception e) {
                log.error("Azure OpenAI 流式对话调用失败", e);
                return Flux.error(new RuntimeException("Azure OpenAI 流式对话调用失败: " + e.getMessage(), e));
            }
        }

        @Override
        public EmbeddingResponse embed(EmbeddingRequest request) {
            try {
                Map<String, Object> requestBody = new HashMap<>();
                String deploymentId = request.getModel() != null ? request.getModel() : "text-embedding-3-small";
                requestBody.put("input", request.getInputs());
                
                String response = webClient.post()
                        .uri(uriBuilder -> uriBuilder
                                .path("/deployments/{deploymentId}/embeddings")
                                .queryParam("api-version", "2024-02-15-preview")
                                .build(deploymentId))
                        .bodyValue(requestBody)
                        .retrieve()
                        .bodyToMono(String.class)
                        .block(TIMEOUT);

                return parseEmbeddingResponse(response);
            } catch (Exception e) {
                log.error("Azure OpenAI 向量化调用失败", e);
                throw new BusinessException("Azure OpenAI 向量化调用失败: " + e.getMessage());
            }
        }

        @Override
        public ModelInfo getModelInfo() {
            return ModelInfo.builder()
                    .provider("azure")
                    .providerName("Azure OpenAI")
                    .available(validateConfig())
                    .build();
        }

        @Override
        public boolean validateConfig() { 
            return apiKey != null && !apiKey.isEmpty() && baseUrl != null && !baseUrl.isEmpty(); 
        }

        private Map<String, Object> buildChatRequestBody(ChatRequest request, boolean stream) {
            Map<String, Object> requestBody = new HashMap<>();

            List<Map<String, Object>> messages = new ArrayList<>();
            if (request.getMessages() != null) {
                for (ChatRequest.Message msg : request.getMessages()) {
                    Map<String, Object> messageMap = new HashMap<>();
                    messageMap.put("role", msg.getRole());
                    messageMap.put("content", msg.getContent());
                    messages.add(messageMap);
                }
            }
            requestBody.put("messages", messages);

            if (request.getTemperature() != null) {
                requestBody.put("temperature", request.getTemperature());
            }
            if (request.getMaxTokens() != null) {
                requestBody.put("max_tokens", request.getMaxTokens());
            }
            if (request.getTopP() != null) {
                requestBody.put("top_p", request.getTopP());
            }

            requestBody.put("stream", stream);

            return requestBody;
        }

        private ChatResponse parseChatResponse(String response) throws Exception {
            JsonNode root = objectMapper.readTree(response);
            
            if (root.has("error")) {
                String errorMsg = root.path("error").path("message").asText();
                throw new BusinessException("Azure OpenAI API 错误: " + errorMsg);
            }
            
            JsonNode choices = root.path("choices");
            List<ChatResponse.Choice> choiceList = new ArrayList<>();

            if (choices.isArray()) {
                for (JsonNode choice : choices) {
                    JsonNode message = choice.path("message");
                    
                    ChatResponse.Message msg = ChatResponse.Message.builder()
                            .role(message.path("role").asText("assistant"))
                            .content(message.path("content").asText())
                            .build();
                    
                    // 处理工具调用
                    if (message.has("tool_calls")) {
                        msg = msg.toBuilder().toolCalls(message.path("tool_calls")).build();
                    }
                    
                    choiceList.add(ChatResponse.Choice.builder()
                            .index(choice.path("index").asInt())
                            .message(msg)
                            .finishReason(choice.path("finish_reason").asText("stop"))
                            .build());
                }
            }

            JsonNode usage = root.path("usage");
            return ChatResponse.builder()
                    .id(root.path("id").asText())
                    .model(root.path("model").asText())
                    .choices(choiceList)
                    .usage(ChatResponse.Usage.builder()
                            .promptTokens(usage.path("prompt_tokens").asInt(0))
                            .completionTokens(usage.path("completion_tokens").asInt(0))
                            .totalTokens(usage.path("total_tokens").asInt(0))
                            .build())
                    .build();
        }

        private Flux<String> parseStreamResponse(String line) {
            try {
                if (line.startsWith("data:")) {
                    line = line.substring(5).trim();
                }

                if (line.isEmpty() || line.equals("[DONE]")) {
                    return Flux.empty();
                }

                JsonNode root = objectMapper.readTree(line);
                
                if (root.has("error")) {
                    String errorMsg = root.path("error").path("message").asText();
                    return Flux.error(new RuntimeException("Azure OpenAI API 错误: " + errorMsg));
                }
                
                JsonNode choices = root.path("choices");
                if (choices.isArray() && choices.size() > 0) {
                    JsonNode choice = choices.get(0);
                    JsonNode delta = choice.path("delta");
                    
                    if (!delta.isMissingNode() && delta.has("content")) {
                        String content = delta.path("content").asText();
                        if (content != null && !content.isEmpty()) {
                            return Flux.just(content);
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("解析 Azure OpenAI 流式响应失败: {}", line, e);
            }
            return Flux.empty();
        }

        private EmbeddingResponse parseEmbeddingResponse(String response) throws Exception {
            JsonNode root = objectMapper.readTree(response);
            
            if (root.has("error")) {
                String errorMsg = root.path("error").path("message").asText();
                throw new BusinessException("Azure OpenAI API 错误: " + errorMsg);
            }
            
            JsonNode dataArray = root.path("data");
            List<EmbeddingResponse.Embedding> embeddingList = new ArrayList<>();

            if (dataArray.isArray()) {
                for (JsonNode item : dataArray) {
                    List<Float> vector = new ArrayList<>();
                    JsonNode embeddingNode = item.path("embedding");
                    for (JsonNode val : embeddingNode) {
                        vector.add(val.floatValue());
                    }

                    embeddingList.add(EmbeddingResponse.Embedding.builder()
                            .embedding(vector)
                            .index(item.path("index").asInt())
                            .object(item.path("object").asText("embedding"))
                            .build());
                }
            }

            JsonNode usage = root.path("usage");
            return EmbeddingResponse.builder()
                    .embeddings(embeddingList)
                    .usage(EmbeddingResponse.Usage.builder()
                            .promptTokens(usage.path("prompt_tokens").asInt())
                            .totalTokens(usage.path("total_tokens").asInt())
                            .build())
                    .build();
        }
    }
}