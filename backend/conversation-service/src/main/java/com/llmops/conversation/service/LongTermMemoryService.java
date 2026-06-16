package com.llmops.conversation.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.conversation.client.AIServiceClient;
import com.llmops.conversation.dto.LongTermMemoryDTO;
import com.llmops.conversation.entity.LongTermMemory;
import com.llmops.conversation.entity.Message;
import com.llmops.conversation.repository.LongTermMemoryRepository;
import com.llmops.conversation.repository.MessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 长期记忆服务
 * 负责对话摘要的生成、存储和检索
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LongTermMemoryService {

    private final LongTermMemoryRepository memoryRepository;
    private final MessageRepository messageRepository;
    private final ObjectMapper objectMapper;
    private final AIServiceClient aiServiceClient;

    @Value("${memory.summary.enabled:true}")
    private boolean summaryEnabled;

    @Value("${memory.summary.model:qwen-max}")
    private String summaryModel;

    @Value("${memory.keywords.enabled:true}")
    private boolean keywordsEnabled;

    // 摘要触发的消息数量阈值
    private static final int SUMMARY_TRIGGER_COUNT = 10;
    
    // 默认保留的记忆数量
    private static final int MAX_MEMORIES_PER_APP = 100;

    /**
     * 检查是否需要生成摘要并生成
     */
    @Async
    @Transactional
    public void checkAndGenerateSummary(UUID appId, UUID conversationId, UUID workspaceId) {
        try {
            // 获取该会话的消息数量
            long messageCount = messageRepository.countByConversationId(conversationId);
            
            // 每 N 条消息生成一次摘要
            if (messageCount > 0 && messageCount % SUMMARY_TRIGGER_COUNT == 0) {
                log.info("触发摘要生成: appId={}, conversationId={}, workspaceId={}, messageCount={}", 
                        appId, conversationId, workspaceId, messageCount);
                generateSummary(appId, conversationId, workspaceId);
            }
        } catch (Exception e) {
            log.error("检查摘要生成失败", e);
        }
    }

    /**
     * 生成对话摘要
     */
    @Transactional
    public LongTermMemoryDTO generateSummary(UUID appId, UUID conversationId, UUID workspaceId) {
        // 获取最近的消息
        List<Message> recentMessages = messageRepository.findTop20ByConversationIdOrderByCreatedAtDesc(conversationId);
        
        if (recentMessages.isEmpty()) {
            log.warn("没有消息可以生成摘要: conversationId={}", conversationId);
            return null;
        }

        // 构建对话文本
        StringBuilder conversationText = new StringBuilder();
        Collections.reverse(recentMessages); // 按时间正序
        for (Message msg : recentMessages) {
            conversationText.append(msg.getRole())
                    .append(": ")
                    .append(msg.getContent())
                    .append("\n");
        }

        // 生成摘要内容（这里简化处理，实际应调用LLM生成）
        String summaryContent = generateSummaryContent(conversationText.toString(), workspaceId);
        
        // 提取关键词
        List<String> keywords = extractKeywords(conversationText.toString(), workspaceId);

        // 创建记忆
        LongTermMemory memory = new LongTermMemory();
        memory.setAppId(appId);
        memory.setConversationId(conversationId);
        memory.setMemoryType(LongTermMemoryDTO.TYPE_SUMMARY);
        memory.setContent(summaryContent);
        memory.setImportanceScore(0.7); // 摘要默认较高重要性
        memory.setKeywords(keywords);
        memory.setSourceMessageIds(recentMessages.stream()
                .map(Message::getId)
                .collect(Collectors.toList()));
        memory.setAccessCount(0);
        memory.setIsActive(true);

        memory = memoryRepository.save(memory);
        log.info("生成摘要成功: memoryId={}, appId={}", memory.getId(), appId);

        // 清理过旧的记忆
        cleanupOldMemories(appId);

        return convertToDTO(memory);
    }

    /**
     * 添加用户偏好记忆
     */
    @Transactional
    public LongTermMemoryDTO addPreference(UUID appId, String preference, Double importanceScore) {
        LongTermMemory memory = new LongTermMemory();
        memory.setAppId(appId);
        memory.setMemoryType(LongTermMemoryDTO.TYPE_PREFERENCE);
        memory.setContent(preference);
        memory.setImportanceScore(importanceScore != null ? importanceScore : 0.8);
        memory.setKeywords(extractKeywordsSimple(preference));
        memory.setIsActive(true);

        memory = memoryRepository.save(memory);
        return convertToDTO(memory);
    }

    /**
     * 添加关键事实记忆
     */
    @Transactional
    public LongTermMemoryDTO addFact(UUID appId, String fact, Double importanceScore, List<String> keywords) {
        LongTermMemory memory = new LongTermMemory();
        memory.setAppId(appId);
        memory.setMemoryType(LongTermMemoryDTO.TYPE_FACT);
        memory.setContent(fact);
        memory.setImportanceScore(importanceScore != null ? importanceScore : 0.6);
        memory.setKeywords(keywords != null ? keywords : extractKeywordsSimple(fact));
        memory.setIsActive(true);

        memory = memoryRepository.save(memory);
        return convertToDTO(memory);
    }

    /**
     * 获取应用的上下文记忆（用于注入到prompt）
     */
    @Transactional
    public String getContextMemories(UUID appId, int maxMemories) {
        List<LongTermMemory> memories = memoryRepository.findTopMemories(appId, maxMemories);
        
        if (memories.isEmpty()) {
            return "";
        }

        StringBuilder context = new StringBuilder();
        context.append("## 长期记忆上下文\n");
        context.append("以下是之前的对话摘要和重要信息，请在回答时参考：\n\n");

        for (LongTermMemory memory : memories) {
            // 增加访问计数
            memoryRepository.incrementAccessCount(memory.getId());
            
            String typeLabel = getTypeLabel(memory.getMemoryType());
            context.append("**").append(typeLabel).append("**: ")
                    .append(memory.getContent())
                    .append("\n\n");
        }

        return context.toString();
    }

    /**
     * 获取应用的所有记忆
     */
    public List<LongTermMemoryDTO> getMemoriesByAppId(UUID appId) {
        return memoryRepository.findByAppIdAndIsActiveTrueOrderByImportanceScoreDesc(appId)
                .stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * 获取指定类型的记忆
     */
    public List<LongTermMemoryDTO> getMemoriesByType(UUID appId, String memoryType) {
        return memoryRepository.findByAppIdAndMemoryTypeAndIsActiveTrueOrderByImportanceScoreDesc(appId, memoryType)
                .stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * 搜索记忆
     */
    public List<LongTermMemoryDTO> searchMemories(UUID appId, String keyword) {
        return memoryRepository.searchByKeyword(appId, keyword)
                .stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * 更新记忆重要性
     */
    @Transactional
    public LongTermMemoryDTO updateImportance(UUID memoryId, Double importanceScore) {
        LongTermMemory memory = memoryRepository.findById(memoryId)
                .orElseThrow(() -> new RuntimeException("记忆不存在: " + memoryId));
        memory.setImportanceScore(importanceScore);
        memory = memoryRepository.save(memory);
        return convertToDTO(memory);
    }

    /**
     * 删除记忆（软删除）
     */
    @Transactional
    public void deleteMemory(UUID memoryId) {
        LongTermMemory memory = memoryRepository.findById(memoryId)
                .orElseThrow(() -> new RuntimeException("记忆不存在: " + memoryId));
        memory.setIsActive(false);
        memoryRepository.save(memory);
    }

    /**
     * 删除应用的所有记忆
     */
    @Transactional
    public void deleteAllMemories(UUID appId) {
        memoryRepository.softDeleteByAppId(appId);
    }

    /**
     * 定时清理过期记忆
     */
    @Scheduled(fixedRate = 3600000) // 每小时执行一次
    @Transactional
    public void cleanupExpiredMemories() {
        try {
            int deleted = memoryRepository.softDeleteExpiredMemories(LocalDateTime.now());
            if (deleted > 0) {
                log.info("清理过期记忆: {} 条", deleted);
            }
        } catch (Exception e) {
            log.error("清理过期记忆失败", e);
        }
    }

    /**
     * 清理过旧的记忆，保持数量在限制内
     */
    private void cleanupOldMemories(UUID appId) {
        long count = memoryRepository.countByAppIdAndIsActiveTrue(appId);
        if (count > MAX_MEMORIES_PER_APP) {
            log.info("记忆数量超过限制，开始清理: appId={}, count={}", appId, count);
            // 软删除重要性最低的旧记忆
            // 这里简化处理，实际可以更复杂的策略
        }
    }

    /**
     * 生成摘要内容
     * 使用 LLM 生成更准确、更简洁的摘要
     */
    private String generateSummaryContent(String conversationText, UUID workspaceId) {
        if (!summaryEnabled) {
            // 禁用 LLM 摘要时使用简单截取
            if (conversationText.length() > 500) {
                return conversationText.substring(0, 500) + "...";
            }
            return conversationText;
        }
        
        // 如果没有 workspaceId，使用降级处理
        if (workspaceId == null) {
            log.warn("缺少 workspaceId，使用简单截取生成摘要");
            if (conversationText.length() > 500) {
                return conversationText.substring(0, 500) + "...";
            }
            return conversationText;
        }

        try {
            // 构建摘要生成提示词
            String prompt = buildSummaryPrompt(conversationText);
            
            // 调用 AI 服务生成摘要（使用工作空间级API）
            AIServiceClient.ChatRequest request = new AIServiceClient.ChatRequest(
                    summaryModel,
                    List.of(new AIServiceClient.ChatRequest.Message("user", prompt)),
                    0.3,  // 较低的温度，保持摘要稳定性
                    500,  // 限制摘要长度
                    false
            );

            var result = aiServiceClient.chatWithWorkspace(workspaceId, request);
            AIServiceClient.ChatResponse response = result != null && result.isSuccess() ? result.getData() : null;
            
            if (response != null && response.content() != null) {
                log.debug("LLM 摘要生成成功: 原文长度={}, 摘要长度={}", 
                        conversationText.length(), response.content().length());
                return response.content().trim();
            }
            
        } catch (Exception e) {
            log.warn("LLM 摘要生成失败，使用简单截取: {}", e.getMessage());
        }

        // 降级处理：截取前500字符
        if (conversationText.length() > 500) {
            return conversationText.substring(0, 500) + "...";
        }
        return conversationText;
    }

    /**
     * 构建摘要生成提示词
     */
    private String buildSummaryPrompt(String conversationText) {
        // 截取过长的对话文本
        String truncatedText = conversationText.length() > 3000 
                ? conversationText.substring(0, 3000) + "..." 
                : conversationText;
        
        return String.format("""
            请为以下对话生成一个简洁的摘要，要求：
            1. 概括对话的主要内容和讨论的话题
            2. 提取关键信息和结论
            3. 控制在100-200字以内
            4. 使用第三人称叙述
            
            对话内容：
            %s
            
            请直接输出摘要内容，不要包含其他说明：
            """, truncatedText);
    }

    /**
     * 提取关键词
     * 使用 LLM 提取更准确的关键词
     */
    private List<String> extractKeywords(String text, UUID workspaceId) {
        if (!keywordsEnabled) {
            // 禁用 LLM 关键词提取时使用简单方法
            return extractKeywordsSimple(text);
        }
        
        // 如果没有 workspaceId，使用降级处理
        if (workspaceId == null) {
            log.warn("缺少 workspaceId，使用简单方法提取关键词");
            return extractKeywordsSimple(text);
        }

        try {
            // 构建关键词提取提示词
            String prompt = buildKeywordsPrompt(text);
            
            // 调用 AI 服务提取关键词（使用工作空间级API）
            AIServiceClient.ChatRequest request = new AIServiceClient.ChatRequest(
                    summaryModel,
                    List.of(new AIServiceClient.ChatRequest.Message("user", prompt)),
                    0.1,  // 更低的温度，保持关键词一致性
                    100,
                    false
            );

            var result = aiServiceClient.chatWithWorkspace(workspaceId, request);
            AIServiceClient.ChatResponse response = result != null && result.isSuccess() ? result.getData() : null;
            
            if (response != null && response.content() != null) {
                List<String> keywords = parseKeywords(response.content().trim());
                log.debug("LLM 关键词提取成功: keywords={}", keywords);
                return keywords;
            }
            
        } catch (Exception e) {
            log.warn("LLM 关键词提取失败，使用简单方法: {}", e.getMessage());
        }

        // 降级处理
        return extractKeywordsSimple(text);
    }

    /**
     * 构建关键词提取提示词
     */
    private String buildKeywordsPrompt(String text) {
        // 截取过长的文本
        String truncatedText = text.length() > 1000 
                ? text.substring(0, 1000) + "..." 
                : text;
        
        return String.format("""
            请从以下文本中提取5-10个最重要的关键词。
            
            要求：
            1. 关键词应反映文本的核心主题
            2. 优先提取专业术语和重要概念
            3. 避免提取常见的停用词
            4. 每个关键词不超过4个字
            
            文本内容：
            %s
            
            请直接输出关键词，用逗号分隔，不要包含其他内容：
            """, truncatedText);
    }

    /**
     * 解析 LLM 返回的关键词
     */
    private List<String> parseKeywords(String response) {
        if (response == null || response.isEmpty()) {
            return Collections.emptyList();
        }

        // 处理多种格式：逗号分隔、顿号分隔、换行分隔
        String[] parts = response.split("[,，、\\n\\r]+");
        
        return Arrays.stream(parts)
                .map(String::trim)
                .filter(s -> !s.isEmpty() && s.length() <= 10)
                .distinct()
                .limit(10)
                .collect(Collectors.toList());
    }

    /**
     * 简单的关键词提取方法
     */
    private List<String> extractKeywordsSimple(String text) {
        List<String> keywords = new ArrayList<>();
        
        // 中文关键词提取（基于词频）
        Map<String, Integer> wordFreq = new HashMap<>();
        String[] words = text.split("[\\s,\\u3000\\u3001\\u3002\\uff01\\uff1f\\uff1b\\uff1a\\u201c\\u201d\\u2018\\u2019\\uff08\\uff09\\u3010\\u3011\\u300a\\u300b\\n\\r]+");
        
        // 停用词列表
        Set<String> stopWords = new HashSet<>(Arrays.asList(
                "的", "是", "在", "了", "和", "与", "或", "我", "你", "他", "她", "它",
                "这", "那", "有", "没", "不", "就", "也", "都", "会", "能", "要", "可以",
                "什么", "怎么", "如何", "为什么", "哪", "谁", "哪里", "多少",
                "the", "a", "an", "is", "are", "was", "were", "be", "been", "being",
                "have", "has", "had", "do", "does", "did", "will", "would", "could", "should",
                "i", "you", "he", "she", "it", "we", "they", "this", "that", "these", "those"
        ));
        
        for (String word : words) {
            // 过滤条件
            if (word.length() >= 2 && word.length() <= 8 && !stopWords.contains(word.toLowerCase())) {
                // 检查是否包含中文字符或英文单词
                if (word.matches(".*[\\u4e00-\\u9fa5].*") || word.matches("[a-zA-Z]{2,}")) {
                    wordFreq.merge(word, 1, Integer::sum);
                }
            }
        }
        
        // 按词频排序取前10个
        return wordFreq.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(10)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }

    /**
     * 获取类型标签
     */
    private String getTypeLabel(String memoryType) {
        switch (memoryType) {
            case LongTermMemoryDTO.TYPE_SUMMARY:
                return "对话摘要";
            case LongTermMemoryDTO.TYPE_FACT:
                return "关键事实";
            case LongTermMemoryDTO.TYPE_PREFERENCE:
                return "用户偏好";
            case LongTermMemoryDTO.TYPE_EVENT:
                return "重要事件";
            default:
                return "记忆";
        }
    }

    /**
     * 转换为DTO
     */
    private LongTermMemoryDTO convertToDTO(LongTermMemory memory) {
        return LongTermMemoryDTO.builder()
                .id(memory.getId())
                .appId(memory.getAppId())
                .conversationId(memory.getConversationId())
                .memoryType(memory.getMemoryType())
                .content(memory.getContent())
                .importanceScore(memory.getImportanceScore())
                .sourceMessageIds(memory.getSourceMessageIds())
                .keywords(memory.getKeywords())
                .accessCount(memory.getAccessCount())
                .lastUsedAt(memory.getLastUsedAt())
                .expiresAt(memory.getExpiresAt())
                .isActive(memory.getIsActive())
                .createdAt(memory.getCreatedAt())
                .updatedAt(memory.getUpdatedAt())
                .build();
    }
}
