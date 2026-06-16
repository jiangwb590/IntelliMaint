package com.llmops.conversation.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.Result;
import com.llmops.conversation.client.KnowledgeServiceClient;
import com.llmops.conversation.client.PromptServiceClient;
import com.llmops.conversation.client.WorkflowServiceClient;
import com.llmops.conversation.dto.DebugChatRequest;
import com.llmops.conversation.entity.Conversation;
import com.llmops.conversation.entity.Message;
import com.llmops.conversation.repository.ConversationRepository;
import com.llmops.conversation.repository.MessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.loadbalancer.LoadBalancerClient;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

/**
 * 流式聊天服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StreamingChatService {

    private final WebClient webClient;
    private final LoadBalancerClient loadBalancerClient;
    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final LongTermMemoryService longTermMemoryService;
    private final ContentReviewService contentReviewService;
    private final PromptServiceClient promptServiceClient;
    private final KnowledgeServiceClient knowledgeServiceClient;
    private final WorkflowServiceClient workflowServiceClient;
    private final ObjectMapper objectMapper;

    /**
     * 流式调试对话
     */
    public Flux<String> debugChatStream(DebugChatRequest request, UUID userId, UUID workspaceId) {
        AtomicReference<Conversation> conversationRef = new AtomicReference<>();
        AtomicReference<Message> userMessageRef = new AtomicReference<>();
        StringBuilder fullContent = new StringBuilder();
        
        // 保存 workspaceId 供后续使用
        final UUID finalWorkspaceId = workspaceId;

        // 审查用户输入
        Map<String, Object> reviewConfig = request.getContentReview();
        log.info("内容审查配置: {}", reviewConfig);
        log.info("内容审查是否启用: {}", contentReviewService.isReviewEnabled(reviewConfig));
        
        if (contentReviewService.isReviewEnabled(reviewConfig) && 
            contentReviewService.isInputReviewEnabled(reviewConfig)) {
            
            List<String> sensitiveWords = contentReviewService.getSensitiveWords(reviewConfig);
            String action = contentReviewService.getAction(reviewConfig);
            
            log.info("开始审查用户输入, 敏感词列表: {}, 处理动作: {}", sensitiveWords, action);
            
            ContentReviewService.ReviewResult reviewResult = contentReviewService.review(
                request.getContent(), sensitiveWords, action
            );
            
            if (reviewResult.isBlocked()) {
                // 用户输入被拦截
                log.warn("用户输入被内容审查拦截: {}", reviewResult.getMatchedWords());
                return Flux.just("[BLOCKED] " + reviewResult.getReason());
            }
            
            // 如果是替换模式，使用处理后的内容
            if (action.equals("replace") && !reviewResult.getMatchedWords().isEmpty()) {
                request.setContent(reviewResult.getProcessedContent());
                log.info("用户输入敏感词已替换: {}", reviewResult.getMatchedWords());
            }
        } else {
            log.info("内容审查未启用或用户输入审查未启用，跳过审查");
        }

        // 如果有智能体编排ID，使用多智能体执行
        if (request.getAgentOrchestrationId() != null) {
            log.info("使用智能体编排执行: orchestrationId={}", request.getAgentOrchestrationId());
            return executeWithAgentOrchestration(request, userId, workspaceId, reviewConfig, conversationRef, userMessageRef);
        }

        return Mono.fromCallable(() -> {
                    // 获取或创建会话
                    Conversation conversation = getOrCreateConversation(request, userId, workspaceId);
                    conversationRef.set(conversation);

                    // 保存用户消息
                    Message userMessage = saveUserMessage(conversation.getId(), request.getContent());
                    userMessageRef.set(userMessage);

                    return buildChatRequest(request, conversation.getId());
                })
                .subscribeOn(Schedulers.boundedElastic())
                .flatMapMany(chatRequest -> streamChat(chatRequest, reviewConfig, finalWorkspaceId))
                .doOnNext(chunk -> fullContent.append(chunk))
                .doOnComplete(() -> {
                    // 在 boundedElastic 调度器上执行阻塞的数据库操作
                    Schedulers.boundedElastic().schedule(() -> {
                        try {
                            String finalContent = fullContent.toString();
                            
                            // 审查 AI 输出
                            if (contentReviewService.isReviewEnabled(reviewConfig) && 
                                contentReviewService.isOutputReviewEnabled(reviewConfig)) {
                                
                                List<String> sensitiveWords = contentReviewService.getSensitiveWords(reviewConfig);
                                String action = contentReviewService.getAction(reviewConfig);
                                
                                ContentReviewService.ReviewResult reviewResult = contentReviewService.review(
                                    finalContent, sensitiveWords, action
                                );
                                
                                if (reviewResult.isBlocked()) {
                                    log.warn("AI输出被内容审查拦截: {}", reviewResult.getMatchedWords());
                                    // 使用替代内容
                                    finalContent = "[内容审查] 该回复包含不适宜内容，已被系统拦截。";
                                } else if (action.equals("replace") && !reviewResult.getMatchedWords().isEmpty()) {
                                    finalContent = reviewResult.getProcessedContent();
                                    log.info("AI输出敏感词已替换: {}", reviewResult.getMatchedWords());
                                }
                            }
                            
                            saveAssistantMessageSync(conversationRef.get(), userMessageRef.get(), finalContent);
                            
                            // 触发长期记忆检查
                            if (Boolean.TRUE.equals(request.getEnableLongTermMemory()) && conversationRef.get() != null) {
                                try {
                                    longTermMemoryService.checkAndGenerateSummary(
                                            conversationRef.get().getAppId(),
                                            conversationRef.get().getId(),
                                            conversationRef.get().getWorkspaceId()
                                    );
                                } catch (Exception e) {
                                    log.warn("长期记忆检查失败: {}", e.getMessage());
                                }
                            }
                        } catch (Exception e) {
                            log.error("保存 AI 消息失败", e);
                        }
                    });
                })
                .doOnError(error -> log.error("流式对话出错", error));
    }

    /**
     * 使用智能体编排执行对话（智能路由）
     */
    private Flux<String> executeWithAgentOrchestration(
            DebugChatRequest request,
            UUID userId,
            UUID workspaceId,
            Map<String, Object> reviewConfig,
            AtomicReference<Conversation> conversationRef,
            AtomicReference<Message> userMessageRef) {
        
        StringBuilder fullContent = new StringBuilder();
        
        return Mono.fromCallable(() -> {
                    // 获取或创建会话
                    Conversation conversation = getOrCreateConversation(request, userId, workspaceId);
                    conversationRef.set(conversation);

                    // 保存用户消息
                    Message userMessage = saveUserMessage(conversation.getId(), request.getContent());
                    userMessageRef.set(userMessage);

                    return conversation;
                })
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(conversation -> {
                    // 第一步：让大模型判断是否需要调用 Agent
                    return shouldCallAgent(request)
                            .flatMap(shouldCall -> {
                                if (shouldCall) {
                                    log.info("大模型判断需要调用 Agent，开始执行智能体编排");
                                    // 调用多智能体编排执行
                                    try {
                                        var executeRequest = new WorkflowServiceClient.ExecuteRequest(request.getContent());
                                        var result = workflowServiceClient.executeOrchestration(request.getAgentOrchestrationId(), executeRequest);
                                        
                                        if (result != null && result.isSuccess() && result.getData() != null) {
                                            String output = result.getData().output();
                                            log.info("多智能体执行成功, 输出长度: {}", output != null ? output.length() : 0);
                                            return Mono.just(output != null ? output : "执行完成，但无输出");
                                        } else {
                                            String errorMsg = result != null ? result.getMessage() : "执行失败";
                                            log.warn("多智能体执行失败: {}", errorMsg);
                                            return Mono.just("[ERROR] 智能体编排执行失败: " + errorMsg);
                                        }
                                    } catch (Exception e) {
                                        log.error("调用多智能体编排异常", e);
                                        return Mono.just("[ERROR] 智能体编排调用异常: " + e.getMessage());
                                    }
                                } else {
                                    log.info("大模型判断不需要调用 Agent，直接回复");
                                    // 不需要调用 Agent，直接使用普通对话
                                    Map<String, Object> chatRequest = buildChatRequest(request, conversation.getId());
                                    return executeDirectChat(chatRequest, reviewConfig, workspaceId);
                                }
                            });
                })
                .flatMapMany(output -> {
                    // 将输出转换为流式格式（模拟流式输出）
                    if (output.startsWith("[ERROR]")) {
                        return Flux.just(output);
                    }
                    
                    // 审查 AI 输出
                    String finalOutput = output;
                    if (contentReviewService.isReviewEnabled(reviewConfig) && 
                        contentReviewService.isOutputReviewEnabled(reviewConfig)) {
                        
                        List<String> sensitiveWords = contentReviewService.getSensitiveWords(reviewConfig);
                        String action = contentReviewService.getAction(reviewConfig);
                        
                        ContentReviewService.ReviewResult reviewResult = contentReviewService.review(
                            output, sensitiveWords, action
                        );
                        
                        if (reviewResult.isBlocked()) {
                            log.warn("AI输出被内容审查拦截: {}", reviewResult.getMatchedWords());
                            finalOutput = "[内容审查] 该回复包含不适宜内容，已被系统拦截。";
                        } else if (action.equals("replace") && !reviewResult.getMatchedWords().isEmpty()) {
                            finalOutput = reviewResult.getProcessedContent();
                            log.info("AI输出敏感词已替换: {}", reviewResult.getMatchedWords());
                        }
                    }
                    
                    // 保存 AI 消息
                    String savedOutput = finalOutput;
                    Schedulers.boundedElastic().schedule(() -> {
                        try {
                            saveAssistantMessageSync(conversationRef.get(), userMessageRef.get(), savedOutput);
                        } catch (Exception e) {
                            log.error("保存 AI 消息失败", e);
                        }
                    });
                    
                    // 按句子或段落分割，模拟流式输出
                    return splitToStream(finalOutput);
                })
                .doOnError(error -> log.error("智能体编排执行出错", error));
    }

    /**
     * 让大模型判断是否需要调用 Agent
     */
    private Mono<Boolean> shouldCallAgent(DebugChatRequest request) {
        try {
            // 获取智能体编排信息
            var orchestrationResult = workflowServiceClient.getOrchestration(request.getAgentOrchestrationId());
            if (orchestrationResult == null || !orchestrationResult.isSuccess() || orchestrationResult.getData() == null) {
                log.warn("无法获取智能体编排信息，默认不调用");
                return Mono.just(false);
            }
            
            var orchestration = orchestrationResult.getData();
            String agentDescription = orchestration.name() + ": " + orchestration.description();
            String agentMode = orchestration.mode();
            
            // 构建意图判断的提示词
            String intentPrompt = buildIntentPrompt(request.getContent(), request.getSystemPrompt(), agentDescription, agentMode);
            
            // 调用大模型判断意图
            String aiServiceUrl = getAIServiceUrl();
            Map<String, Object> chatRequest = new HashMap<>();
            chatRequest.put("model", "qwen-max");
            chatRequest.put("messages", List.of(
                Map.of("role", "system", "content", intentPrompt),
                Map.of("role", "user", "content", "用户问题：" + request.getContent() + "\n\n请判断是否需要调用智能体。")
            ));
            chatRequest.put("temperature", 0.1); // 低温度，更确定的输出
            chatRequest.put("maxTokens", 10);
            
            return webClient.post()
                    .uri(aiServiceUrl + "/ai/internal/chat")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Workspace-Id", "00000000-0000-0000-0000-000000000001") // 使用默认工作空间
                    .bodyValue(chatRequest)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .map(response -> {
                        log.info("大模型意图判断响应: {}", response);
                        // 解析 Result<ChatResponse> 格式
                        // { "code": 200, "data": { "content": "YES" } }
                        try {
                            Map<String, Object> data = (Map<String, Object>) response.get("data");
                            if (data != null) {
                                String content = (String) data.get("content");
                                log.info("意图判断内容: {}", content);
                                boolean shouldCall = content != null && content.toUpperCase().contains("YES");
                                log.info("意图判断结果: {}", shouldCall ? "需要调用Agent" : "直接回复");
                                return shouldCall;
                            }
                        } catch (Exception e) {
                            log.warn("解析意图判断响应失败: {}", e.getMessage());
                        }
                        return false;
                    })
                    .onErrorResume(e -> {
                        log.warn("意图判断失败，默认不调用 Agent: {}", e.getMessage());
                        return Mono.just(false);
                    });
        } catch (Exception e) {
            log.error("获取智能体编排信息失败", e);
            return Mono.just(false);
        }
    }
    
    /**
     * 构建意图判断提示词
     */
    private String buildIntentPrompt(String userMessage, String systemPrompt, String agentDescription, String agentMode) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("你是一个智能路由判断器。你的任务是判断用户的问题是否需要调用智能体编排来处理。\n\n");
        
        prompt.append("## 系统角色设定\n");
        if (systemPrompt != null && !systemPrompt.isEmpty()) {
            prompt.append(systemPrompt).append("\n\n");
        }
        
        prompt.append("## 可用的智能体编排\n");
        prompt.append(agentDescription).append("\n");
        prompt.append("编排模式：").append(agentMode).append("\n\n");
        
        prompt.append("## 判断规则\n");
        prompt.append("1. 如果用户的问题明确需要使用智能体编排来处理（如涉及代码、特定领域专业问题等），回答 YES\n");
        prompt.append("2. 如果用户的问题是一般性对话、问候、能力询问等，不需要调用智能体编排，回答 NO\n");
        prompt.append("3. 如果用户问题模糊或不确定，默认回答 NO\n\n");
        
        prompt.append("## 重要提示\n");
        prompt.append("- 用户问\"你可以帮我解决哪些问题\"、\"你有什么能力\"、\"你好\"等一般性问题，回答 NO\n");
        prompt.append("- 用户提供代码片段、明确要求代码优化、调试等，回答 YES\n");
        prompt.append("- 只需要回答 YES 或 NO，不要解释\n");
        
        return prompt.toString();
    }
    
    /**
     * 直接调用大模型对话（不使用 Agent）
     */
    private Mono<String> executeDirectChat(Map<String, Object> chatRequest, Map<String, Object> reviewConfig, UUID workspaceId) {
        StringBuilder fullResponse = new StringBuilder();
        
        return streamChat(chatRequest, reviewConfig, workspaceId)
                .collectList()
                .map(chunks -> String.join("", chunks));
    }

    /**
     * 将文本分割为流式输出（模拟流式效果）
     */
    private Flux<String> splitToStream(String text) {
        if (text == null || text.isEmpty()) {
            return Flux.empty();
        }
        
        // 按段落或句子分割，每次返回一部分
        List<String> chunks = new ArrayList<>();
        int chunkSize = 50; // 每次返回约50个字符
        int length = text.length();
        
        for (int i = 0; i < length; i += chunkSize) {
            int end = Math.min(i + chunkSize, length);
            chunks.add(text.substring(i, end));
        }
        
        // 使用延迟模拟流式效果
        return Flux.fromIterable(chunks)
                .delayElements(java.time.Duration.ofMillis(30));
    }

    /**
     * 获取 AI 服务 URL（支持服务发现）
     */
    private String getAIServiceUrl() {
        try {
            ServiceInstance instance = loadBalancerClient.choose("ai-service");
            if (instance != null) {
                String url = String.format("%s://%s:%d", instance.getScheme(), instance.getHost(), instance.getPort());
                log.debug("通过服务发现获取 AI 服务: {}", url);
                return url;
            }
        } catch (Exception e) {
            log.warn("服务发现失败，使用默认 URL: {}", e.getMessage());
        }
        // 回退到默认 URL
        return "http://localhost:8086";
    }

    /**
     * 流式调用 AI 服务
     */
    private Flux<String> streamChat(Map<String, Object> chatRequest) {
        return streamChat(chatRequest, null, null);
    }

    /**
     * 流式调用 AI 服务（带审查配置）
     */
    private Flux<String> streamChat(Map<String, Object> chatRequest, Map<String, Object> reviewConfig) {
        return streamChat(chatRequest, reviewConfig, null);
    }

    /**
     * 流式调用 AI 服务（带审查配置和工作空间ID）
     * 如果请求中包含工具定义，则使用同步调用来处理工具调用循环
     */
    @SuppressWarnings("unchecked")
    private Flux<String> streamChat(Map<String, Object> chatRequest, Map<String, Object> reviewConfig, UUID workspaceId) {
        String aiServiceUrl = getAIServiceUrl();
        log.info("调用 AI 流式服务: {}, workspaceId: {}", aiServiceUrl, workspaceId);
        
        // 检查是否有工具定义（使用包含 pluginId 的原始工具列表）
        List<Map<String, Object>> toolsWithPluginId = (List<Map<String, Object>>) chatRequest.get("_toolsWithPluginId");
        List<Map<String, Object>> cleanTools = (List<Map<String, Object>>) chatRequest.get("tools");
        
        if (cleanTools != null && !cleanTools.isEmpty()) {
            log.info("检测到 {} 个工具定义，使用同步模式处理工具调用", cleanTools.size());
            // 使用包含 pluginId 的工具列表用于后续执行
            return streamChatWithTools(chatRequest, reviewConfig, workspaceId, aiServiceUrl, toolsWithPluginId != null ? toolsWithPluginId : cleanTools);
        }

        // 使用工作空间级内部 API（流式）
        var requestSpec = webClient.post()
                .uri(aiServiceUrl + "/ai/internal/chat/stream")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .bodyValue(chatRequest);
        
        // 添加工作空间 ID header
        if (workspaceId != null) {
            requestSpec = requestSpec.header("X-Workspace-Id", workspaceId.toString());
        }
        
        // 使用 DataBuffer 接收原始字节，避免编码问题
        return requestSpec.retrieve()
                .bodyToFlux(org.springframework.core.io.buffer.DataBuffer.class)
                .map(buffer -> {
                    byte[] bytes = new byte[buffer.readableByteCount()];
                    buffer.read(bytes);
                    org.springframework.core.io.buffer.DataBufferUtils.release(buffer);
                    return new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
                })
                .doOnNext(rawLine -> log.info("原始数据长度: {}, 内容: [{}]", rawLine.length(), rawLine))
                .filter(line -> line != null && !line.isEmpty())
                .flatMap(this::parseSSELine)
                .doOnNext(chunk -> log.info("返回内容: [{}]", chunk))
                .doOnError(error -> log.error("AI 流式调用失败", error))
                .onErrorResume(error -> {
                    log.error("流式调用异常，返回错误信息", error);
                    return Flux.just("[ERROR] AI 服务调用失败: " + error.getMessage());
                });
    }

    /**
     * 带工具调用的流式聊天
     * 使用同步调用来处理工具调用循环
     */
    @SuppressWarnings("unchecked")
    private Flux<String> streamChatWithTools(
            Map<String, Object> chatRequest,
            Map<String, Object> reviewConfig,
            UUID workspaceId,
            String aiServiceUrl,
            List<Map<String, Object>> tools) {
        
        return Mono.fromCallable(() -> {
                    // 同步调用获取响应
                    String response = callChatSync(chatRequest, workspaceId, aiServiceUrl);
                    log.info("AI 服务同步响应: {}", response != null ? response.substring(0, Math.min(500, response.length())) + "..." : "null");
                    if (response == null || response.isEmpty()) {
                        throw new RuntimeException("AI 服务返回空响应");
                    }
                    return objectMapper.readValue(response, Map.class);
                })
                .subscribeOn(Schedulers.boundedElastic())
                .flatMapMany(response -> {
                    try {
                        log.info("解析响应: {}", response.keySet());
                        
                        // 检查是否有工具调用
                        Map<String, Object> data = (Map<String, Object>) response.get("data");
                        if (data == null) {
                            log.warn("响应中没有 data 字段，响应内容: {}", response);
                            return Flux.just("[ERROR] AI 服务响应格式错误");
                        }
                        
                        List<Map<String, Object>> choices = (List<Map<String, Object>>) data.get("choices");
                        if (choices == null || choices.isEmpty()) {
                            log.warn("响应中没有 choices 字段");
                            return Flux.just("[ERROR] AI 服务响应格式错误");
                        }
                        
                        Map<String, Object> choice = choices.get(0);
                        Map<String, Object> message = (Map<String, Object>) choice.get("message");
                        String finishReason = (String) choice.get("finishReason");
                        
                        log.info("finishReason: {}, message keys: {}", finishReason, message != null ? message.keySet() : "null");
                        
                        // 检查是否需要工具调用 - ChatResponse 使用 toolCalls 字段名
                        Object toolCallsObj = message != null ? message.get("toolCalls") : null;
                        if ("tool_calls".equals(finishReason) || toolCallsObj != null) {
                            log.info("LLM 请求工具调用, finishReason={}, toolCallsObj={}", finishReason, toolCallsObj != null ? "exists" : "null");
                            if (toolCallsObj != null) {
                                // toolCalls 可能是 List 或 JsonNode
                                List<Map<String, Object>> toolCalls;
                                if (toolCallsObj instanceof List) {
                                    toolCalls = (List<Map<String, Object>>) toolCallsObj;
                                } else {
                                    // 如果是其他类型，尝试转换
                                    log.info("toolCalls 类型: {}", toolCallsObj.getClass().getName());
                                    toolCalls = objectMapper.convertValue(toolCallsObj, List.class);
                                }
                                if (toolCalls != null && !toolCalls.isEmpty()) {
                                    log.info("解析到 {} 个工具调用", toolCalls.size());
                                    // 执行工具调用
                                    return executeToolCallsAndContinue(chatRequest, toolCalls, tools, workspaceId, aiServiceUrl);
                                }
                            }
                        }
                        
                        // 没有工具调用，返回内容
                        String content = message != null ? (String) message.get("content") : null;
                        if (content != null && !content.isEmpty()) {
                            return splitToStream(content);
                        }
                        
                        return Flux.just("[ERROR] AI 未返回有效内容");
                    } catch (Exception e) {
                        log.error("处理工具调用响应失败", e);
                        return Flux.just("[ERROR] 处理响应失败: " + e.getMessage());
                    }
                });
    }

    /**
     * 同步调用 AI 服务
     */
    private String callChatSync(Map<String, Object> chatRequest, UUID workspaceId, String aiServiceUrl) {
        try {
            // 设置为非流式
            Map<String, Object> syncRequest = new HashMap<>(chatRequest);
            syncRequest.put("stream", false);
            
            log.info("同步调用 AI 服务: url={}, workspaceId={}", aiServiceUrl, workspaceId);
            log.info("请求内容: model={}, messages={}, tools={}", 
                    syncRequest.get("model"),
                    syncRequest.get("messages") != null ? ((List<?>) syncRequest.get("messages")).size() + " messages" : "null",
                    syncRequest.get("tools") != null ? ((List<?>) syncRequest.get("tools")).size() + " tools" : "null");
            
            var requestSpec = webClient.post()
                    .uri(aiServiceUrl + "/ai/internal/chat")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(syncRequest);
            
            if (workspaceId != null) {
                requestSpec = requestSpec.header("X-Workspace-Id", workspaceId.toString());
            }
            
            String response = requestSpec.retrieve()
                    .bodyToMono(String.class)
                    .block();
            
            log.info("AI 服务响应: {}", response != null ? 
                    (response.length() > 500 ? response.substring(0, 500) + "..." : response) : "null");
            
            if (response == null || response.isEmpty()) {
                log.error("AI 服务返回空响应");
                throw new RuntimeException("AI 服务返回空响应");
            }
            
            return response;
        } catch (Exception e) {
            log.error("同步调用 AI 服务失败", e);
            throw new RuntimeException("AI 服务调用失败: " + e.getMessage(), e);
        }
    }

    /**
     * 执行工具调用并继续对话
     */
    @SuppressWarnings("unchecked")
    private Flux<String> executeToolCallsAndContinue(
            Map<String, Object> originalRequest,
            List<Map<String, Object>> toolCalls,
            List<Map<String, Object>> tools,
            UUID workspaceId,
            String aiServiceUrl) {
        
        try {
            // 获取原始消息列表
            List<Map<String, Object>> messages = new ArrayList<>((List<Map<String, Object>>) originalRequest.get("messages"));
            
            // 添加 assistant 的工具调用消息 - DashScope API 使用下划线命名
            Map<String, Object> assistantMessage = new HashMap<>();
            assistantMessage.put("role", "assistant");
            assistantMessage.put("content", ""); // content 可以为空
            assistantMessage.put("tool_calls", toolCalls);
            messages.add(assistantMessage);
            
            // 执行每个工具调用
            for (Map<String, Object> toolCall : toolCalls) {
                Map<String, Object> function = (Map<String, Object>) toolCall.get("function");
                String toolName = (String) function.get("name");
                String argumentsJson = (String) function.get("arguments");
                String toolCallId = (String) toolCall.get("id");
                
                log.info("执行工具调用: {}({})", toolName, argumentsJson);
                
                try {
                    // 解析参数
                    Map<String, Object> arguments = objectMapper.readValue(argumentsJson, Map.class);
                    
                    // 查找工具对应的插件ID
                    String pluginId = null;
                    for (Map<String, Object> tool : tools) {
                        Map<String, Object> toolFunction = (Map<String, Object>) tool.get("function");
                        if (toolFunction != null && toolName.equals(toolFunction.get("name"))) {
                            pluginId = (String) tool.get("_pluginId");
                            break;
                        }
                    }
                    
                    // 执行工具
                    String toolResult = executeTool(toolName, arguments, pluginId, workspaceId);
                    log.info("工具执行结果: {}", toolResult);
                    
                    // 添加工具结果消息
                    Map<String, Object> toolMessage = new HashMap<>();
                    toolMessage.put("role", "tool");
                    // DashScope API 使用下划线命名
                    toolMessage.put("tool_call_id", toolCallId);
                    toolMessage.put("content", toolResult);
                    messages.add(toolMessage);
                    
                } catch (Exception e) {
                    log.error("执行工具失败: {}", toolName, e);
                    // 添加错误消息
                    Map<String, Object> toolMessage = new HashMap<>();
                    toolMessage.put("role", "tool");
                    toolMessage.put("tool_call_id", toolCallId);
                    toolMessage.put("content", "工具执行失败: " + e.getMessage());
                    messages.add(toolMessage);
                }
            }
            
            // 构建新的请求，继续对话
            Map<String, Object> newRequest = new HashMap<>(originalRequest);
            newRequest.put("messages", messages);
            // 不再需要工具定义，让 LLM 直接回复
            newRequest.remove("tools");
            newRequest.remove("toolChoice");
            
            // 同步调用获取最终响应
            String response = callChatSync(newRequest, workspaceId, aiServiceUrl);
            Map<String, Object> responseMap = objectMapper.readValue(response, Map.class);
            
            Map<String, Object> data = (Map<String, Object>) responseMap.get("data");
            if (data != null) {
                List<Map<String, Object>> choices = (List<Map<String, Object>>) data.get("choices");
                if (choices != null && !choices.isEmpty()) {
                    Map<String, Object> choice = choices.get(0);
                    Map<String, Object> message = (Map<String, Object>) choice.get("message");
                    String content = (String) message.get("content");
                    if (content != null && !content.isEmpty()) {
                        return splitToStream(content);
                    }
                }
            }
            
            return Flux.just("[ERROR] 无法获取最终回复");
            
        } catch (Exception e) {
            log.error("工具调用流程失败", e);
            return Flux.just("[ERROR] 工具调用失败: " + e.getMessage());
        }
    }

    /**
     * 执行单个工具（plugin-service 已移除，暂不支持工具执行）
     */
    private String executeTool(String toolName, Map<String, Object> arguments, String pluginId, UUID workspaceId) {
        log.warn("工具执行功能暂不可用（plugin-service 已移除）: toolName={}", toolName);
        return "工具执行功能暂不可用";
    }

    /**
     * 解析 SSE 行
     */
    private Flux<String> parseSSELine(String line) {
        // SSE 格式可能是：
        // 1. data: 内容\n\n
        // 2. 内容（无前缀）
        
        String[] parts = line.split("\n");
        List<String> results = new ArrayList<>();
        
        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.isEmpty() || trimmed.startsWith(":")) {
                continue;
            }
            
            if (trimmed.startsWith("data:")) {
                String content = trimmed.substring(5).trim();
                if (!content.equals("[DONE]") && !content.isEmpty()) {
                    results.add(content);
                }
            } else if (!trimmed.isEmpty()) {
                // 非 SSE 格式，直接使用
                results.add(trimmed);
            }
        }
        
        return Flux.fromIterable(results);
    }

    /**
     * 解析流式响应块（已弃用）
     */
    @Deprecated
    private Flux<String> parseStreamChunk(String chunk) {
        if (chunk == null || chunk.isEmpty()) {
            return Flux.empty();
        }
        
        // 处理 SSE 格式：data: 内容
        if (chunk.startsWith("data:")) {
            String data = chunk.substring(5).trim();
            if (data.equals("[DONE]") || data.isEmpty()) {
                return Flux.empty();
            }
            return Flux.just(data);
        }
        
        // 非 SSE 格式，直接返回（可能是纯文本）
        return Flux.just(chunk);
    }

    /**
     * 构建聊天请求
     */
    private Map<String, Object> buildChatRequest(DebugChatRequest request, UUID conversationId) {
        // 构建消息列表 - 使用 Object 类型以支持工具调用字段
        List<Map<String, Object>> messages = new ArrayList<>();

        // 获取系统提示词（优先级：请求参数 > 应用关联的 Prompt 模板 > 无）
        String systemPrompt = request.getSystemPrompt();
        
        if (request.getAppId() != null) {
            // app-service 已移除，使用请求中直接提供的知识库ID
            if (systemPrompt == null || systemPrompt.isEmpty()) {
                systemPrompt = getPromptFromApp(request.getAppId(), request.getContent());
            }
        }

        // 使用请求中提供的知识库ID进行RAG检索
        List<UUID> knowledgeBaseIds = request.getKnowledgeBaseIds();
        List<UUID> pluginIds = null;

        // 知识库检索增强（RAG）
        String knowledgeContext = null;
        if (knowledgeBaseIds != null && !knowledgeBaseIds.isEmpty()) {
            knowledgeContext = retrieveKnowledge(knowledgeBaseIds, request.getContent());
        }

        // 构建最终系统提示词（包含知识库上下文和工具使用引导）
        // 先检查是否有工具，如果有则添加工具使用引导
        boolean hasTools = pluginIds != null && !pluginIds.isEmpty();
        String finalSystemPrompt = buildFinalSystemPromptWithTools(systemPrompt, knowledgeContext, hasTools);

        // 添加系统提示词
        if (finalSystemPrompt != null && !finalSystemPrompt.isEmpty()) {
            messages.add(Map.of("role", "system", "content", finalSystemPrompt));
        }

        // 如果有传入历史消息，使用历史消息
        if (request.getHistory() != null && !request.getHistory().isEmpty()) {
            for (DebugChatRequest.MessageItem item : request.getHistory()) {
                messages.add(Map.of("role", item.getRole(), "content", item.getContent()));
            }
        } else {
            // 从数据库加载历史消息
            List<Message> history = messageRepository
                    .findTop20ByConversationIdAndRoleInOrderByCreatedAtDesc(
                            conversationId,
                            List.of(Message.MessageRole.USER, Message.MessageRole.ASSISTANT)
                    );

            // 反转顺序
            for (int i = history.size() - 1; i >= 0; i--) {
                Message msg = history.get(i);
                messages.add(Map.of(
                        "role", msg.getRole().name().toLowerCase(),
                        "content", msg.getContent()
                ));
            }
        }

        // 添加当前用户消息
        messages.add(Map.of("role", "user", "content", request.getContent()));

        // 构建请求
        Map<String, Object> chatRequest = new HashMap<>();
        chatRequest.put("model", request.getModel() != null ? request.getModel() : "qwen-max");
        chatRequest.put("messages", messages);
        chatRequest.put("temperature", request.getTemperature() != null ? request.getTemperature() : 0.7);
        chatRequest.put("maxTokens", request.getMaxTokens() != null ? request.getMaxTokens() : 2048);
        chatRequest.put("stream", true);

        // 获取插件工具定义并添加到请求中
        log.info("检查 pluginIds: isNull={}, isEmpty={}", pluginIds == null, pluginIds != null && pluginIds.isEmpty());
        if (pluginIds != null && !pluginIds.isEmpty()) {
            log.info("开始获取插件工具定义...");
            List<Map<String, Object>> tools = getPluginTools(pluginIds);
            log.info("获取到 {} 个工具定义", tools.size());
            if (!tools.isEmpty()) {
                // 过滤掉 _pluginId 字段，创建干净的请求
                List<Map<String, Object>> cleanTools = new ArrayList<>();
                for (Map<String, Object> tool : tools) {
                    Map<String, Object> cleanTool = new HashMap<>(tool);
                    cleanTool.remove("_pluginId");
                    cleanTools.add(cleanTool);
                }
                chatRequest.put("tools", cleanTools);
                chatRequest.put("toolChoice", "auto"); // 让LLM自动决定是否调用工具
                log.info("已添加 {} 个工具定义到请求中, tools: {}", cleanTools.size(), cleanTools);
                
                // 保存原始工具定义（包含 _pluginId）供后续执行使用
                chatRequest.put("_toolsWithPluginId", tools);
            }
        } else {
            log.info("没有插件ID，跳过工具定义");
        }

        return chatRequest;
    }

    /**
     * 获取插件工具定义（plugin-service 已移除，返回空列表）
     */
    private List<Map<String, Object>> getPluginTools(List<UUID> pluginIds) {
        return new ArrayList<>();
    }

    /**
     * 从知识库检索相关内容
     */
    private String retrieveKnowledge(List<UUID> knowledgeBaseIds, String query) {
        try {
            List<String> ids = knowledgeBaseIds.stream()
                    .map(UUID::toString)
                    .collect(Collectors.toList());
            
            log.info("知识库检索: knowledgeBaseIds={}, query={}", ids, query);
            
            Result<List<KnowledgeServiceClient.SearchResult>> result = 
                    knowledgeServiceClient.batchSearch(ids, query, 5);
            
            if (result == null) {
                log.warn("知识库检索返回null: knowledgeBaseIds={}, query={}", ids, query);
                return null;
            }
            if (!result.isSuccess()) {
                log.warn("知识库检索失败: knowledgeBaseIds={}, code={}, message={}", ids, result.getCode(), result.getMessage());
                return null;
            }
            if (result.getData() == null || result.getData().isEmpty()) {
                log.warn("知识库检索无结果: knowledgeBaseIds={}, query={}", ids, query);
                return null;
            }
            
            List<KnowledgeServiceClient.SearchResult> searchResults = result.getData();
            log.info("知识库检索成功: 找到 {} 条相关内容", searchResults.size());
            
            // 构建知识库上下文
            StringBuilder context = new StringBuilder();
            context.append("以下是从知识库中检索到的相关信息，请基于这些信息回答用户问题：\n\n");
            
            for (int i = 0; i < searchResults.size(); i++) {
                KnowledgeServiceClient.SearchResult sr = searchResults.get(i);
                context.append("【参考文档").append(i + 1);
                if (sr.documentName() != null) {
                    context.append(" - ").append(sr.documentName());
                }
                context.append("】\n");
                context.append(sr.content()).append("\n\n");
            }
            
            return context.toString();
            
        } catch (Exception e) {
            log.error("知识库检索失败: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * 构建最终系统提示词（包含知识库上下文）
     */
    private String buildFinalSystemPrompt(String originalPrompt, String knowledgeContext) {
        if (knowledgeContext == null || knowledgeContext.isEmpty()) {
            return originalPrompt;
        }
        
        StringBuilder finalPrompt = new StringBuilder();
        
        if (originalPrompt != null && !originalPrompt.isEmpty()) {
            finalPrompt.append(originalPrompt).append("\n\n");
        }
        
        finalPrompt.append(knowledgeContext);
        finalPrompt.append("\n请优先使用上述知识库信息回答用户问题，如果知识库中没有相关信息，请明确告知用户。");
        
        return finalPrompt.toString();
    }
    
    /**
     * 构建最终系统提示词（包含知识库上下文和工具使用引导）
     */
    private String buildFinalSystemPromptWithTools(String originalPrompt, String knowledgeContext, boolean hasTools) {
        StringBuilder finalPrompt = new StringBuilder();
        
        if (originalPrompt != null && !originalPrompt.isEmpty()) {
            finalPrompt.append(originalPrompt).append("\n\n");
        }
        
        // 添加知识库上下文
        if (knowledgeContext != null && !knowledgeContext.isEmpty()) {
            finalPrompt.append(knowledgeContext);
            finalPrompt.append("\n请优先使用上述知识库信息回答用户问题，如果知识库中没有相关信息，请明确告知用户。\n\n");
        }
        
        // 添加工具使用引导
        if (hasTools) {
            finalPrompt.append("## 工具使用说明\n");
            finalPrompt.append("你可以使用以下工具来帮助回答用户问题。当用户的问题需要实时数据或特定信息时，请主动调用相应的工具：\n");
            finalPrompt.append("- 天气查询：当用户询问天气情况时，请调用天气工具\n");
            finalPrompt.append("- 搜索功能：当需要搜索信息时，请调用搜索工具\n");
            finalPrompt.append("- 其他工具：根据工具描述判断何时使用\n");
            finalPrompt.append("\n重要：如果用户的问题可以通过工具解决，请直接调用工具，不要告诉用户你无法获取实时数据。\n");
        }
        
        return finalPrompt.length() > 0 ? finalPrompt.toString() : null;
    }

    /**
     * 从应用配置中获取渲染后的 Prompt（app-service 已移除，返回 null）
     */
    private String getPromptFromApp(UUID appId, String userInput) {
        return null;
    }

    /**
     * 获取或创建会话
     */
    private Conversation getOrCreateConversation(DebugChatRequest request, UUID userId, UUID workspaceId) {
        if (request.getConversationId() != null) {
            Conversation conversation = conversationRepository.findById(request.getConversationId())
                    .orElseThrow(() -> new BusinessException("会话不存在"));
            if (!conversation.getUserId().equals(userId)) {
                throw new BusinessException("无权访问此会话");
            }
            return conversation;
        }

        Conversation conversation = new Conversation();
        conversation.setUserId(userId);
        conversation.setWorkspaceId(workspaceId != null ? workspaceId : UUID.randomUUID());
        conversation.setAppId(request.getAppId());
        conversation.setModelName(request.getModel());
        conversation.setTitle("调试对话");
        conversation.setMessageCount(0);
        conversation.setTokenUsage(0L);
        conversation.setIsPinned(false);
        conversation.setCreatedAt(LocalDateTime.now());
        conversation.setUpdatedAt(LocalDateTime.now());
        return conversationRepository.save(conversation);
    }

    /**
     * 保存用户消息
     */
    private Message saveUserMessage(UUID conversationId, String content) {
        Message message = new Message();
        message.setConversationId(conversationId);
        message.setRole(Message.MessageRole.USER);
        message.setContent(content);
        message.setStatus(Message.MessageStatus.COMPLETED);
        message.setCreatedAt(LocalDateTime.now());
        return messageRepository.save(message);
    }

    /**
     * 同步保存 AI 消息（带事务）
     */
    @Transactional
    public void saveAssistantMessageSync(Conversation conversation, Message userMessage, String content) {
        if (conversation == null) {
            log.warn("会话为空，跳过保存 AI 消息");
            return;
        }
        
        Message assistantMessage = new Message();
        assistantMessage.setConversationId(conversation.getId());
        assistantMessage.setParentMessageId(userMessage != null ? userMessage.getId() : null);
        assistantMessage.setRole(Message.MessageRole.ASSISTANT);
        assistantMessage.setContent(content != null ? content : "");
        assistantMessage.setModelName(conversation.getModelName());
        assistantMessage.setStatus(Message.MessageStatus.COMPLETED);
        assistantMessage.setCreatedAt(LocalDateTime.now());
        messageRepository.save(assistantMessage);

        // 更新会话统计
        conversationRepository.updateLastMessageTime(conversation.getId());
        log.info("AI 消息保存成功，会话ID: {}", conversation.getId());
    }
}