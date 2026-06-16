package com.llmops.conversation.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.conversation.dto.SuggestedQuestionsRequest;
import com.llmops.conversation.dto.SuggestedQuestionsResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 建议问题服务
 * 根据对话历史生成用户可能的后续问题
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SuggestionService {

    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    @Value("${ai-service.url:http://localhost:8086}")
    private String aiServiceUrl;

    /**
     * 生成建议问题
     */
    public SuggestedQuestionsResponse generateSuggestions(SuggestedQuestionsRequest request, UUID workspaceId) {
        log.info("生成建议问题: appId={}, conversationId={}, workspaceId={}", 
                request.getAppId(), request.getConversationId(), workspaceId);

        try {
            // 如果没有 workspaceId，返回默认问题
            if (workspaceId == null) {
                log.warn("缺少 workspaceId，返回默认建议问题");
                return getDefaultResponse();
            }
            
            // 构建提示词
            String systemPrompt = buildSuggestionPrompt();
            
            // 构建消息
            List<Map<String, String>> messages = new ArrayList<>();
            messages.add(Map.of("role", "system", "content", systemPrompt));
            
            // 构建用户消息
            StringBuilder userMessage = new StringBuilder();
            userMessage.append("用户最近的问题是：").append(request.getLastUserMessage()).append("\n\n");
            userMessage.append("AI的回复是：").append(request.getLastAssistantMessage()).append("\n\n");
            userMessage.append("请根据以上对话内容，生成3个用户可能想问的后续问题。只输出问题，每行一个问题，不要编号或其他格式。");
            
            messages.add(Map.of("role", "user", "content", userMessage.toString()));

            // 构建请求体
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", "qwen-max");
            requestBody.put("messages", messages);
            requestBody.put("temperature", 0.7);
            requestBody.put("maxTokens", 200);

            // 调用 AI 服务（带 workspaceId）
            String response = webClient.post()
                    .uri(aiServiceUrl + "/ai/chat")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Workspace-Id", workspaceId.toString())
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            // 解析响应
            List<String> questions = parseQuestions(response);
            
            return SuggestedQuestionsResponse.builder()
                    .questions(questions)
                    .build();

        } catch (Exception e) {
            log.error("生成建议问题失败", e);
            return getDefaultResponse();
        }
    }
    
    private SuggestedQuestionsResponse getDefaultResponse() {
        return SuggestedQuestionsResponse.builder()
                .questions(List.of(
                        "能否详细解释一下？",
                        "还有其他相关内容吗？",
                        "这个话题有哪些应用场景？"
                ))
                .build();
    }

    /**
     * 构建建议问题生成提示词
     */
    private String buildSuggestionPrompt() {
        return """
                你是一个对话助手，需要根据对话内容生成用户可能想问的后续问题。
                
                要求：
                1. 生成3个相关的、有价值的后续问题
                2. 问题应该自然、口语化
                3. 问题应该能够引导更深入的讨论
                4. 不要生成过于简单或无意义的问题
                5. 只输出问题本身，每行一个问题，不要编号或其他格式
                
                示例：
                对话内容：AI解释了什么是机器学习
                后续问题：
                机器学习和深度学习有什么区别？
                有哪些常用的机器学习算法？
                如何入门学习机器学习？
                """;
    }

    /**
     * 解析 AI 返回的问题列表
     */
    private List<String> parseQuestions(String response) {
        List<String> questions = new ArrayList<>();
        
        try {
            JsonNode root = objectMapper.readTree(response);
            
            // 处理 Result 包装
            JsonNode data = root.has("data") ? root.path("data") : root;
            
            // 提取内容
            String content = null;
            if (data.has("choices")) {
                JsonNode choices = data.path("choices");
                if (choices.isArray() && choices.size() > 0) {
                    JsonNode message = choices.get(0).path("message");
                    content = message.path("content").asText();
                }
            } else if (data.has("content")) {
                content = data.path("content").asText();
            }
            
            if (content != null && !content.isEmpty()) {
                // 按行分割，过滤空行和编号
                String[] lines = content.split("\n");
                for (String line : lines) {
                    String question = line.trim();
                    // 移除可能的编号前缀
                    question = question.replaceAll("^[0-9]+[.、)\\s]+", "");
                    question = question.replaceAll("^[一二三四五六七八九十]+[.、)\\s]+", "");
                    if (!question.isEmpty() && question.length() > 2) {
                        questions.add(question);
                    }
                }
            }
            
            // 确保最多返回3个问题
            if (questions.size() > 3) {
                questions = questions.subList(0, 3);
            }
            
        } catch (Exception e) {
            log.warn("解析建议问题失败: {}", response, e);
        }
        
        // 如果解析失败，返回默认问题
        if (questions.isEmpty()) {
            questions = List.of(
                    "能否详细解释一下？",
                    "还有其他相关内容吗？",
                    "这个话题有哪些应用场景？"
            );
        }
        
        return questions;
    }
}
