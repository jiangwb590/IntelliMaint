package com.llmops.conversation.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Pattern;

/**
 * 内容审查服务
 */
@Slf4j
@Service
public class ContentReviewService {

    /**
     * 审查结果
     */
    public static class ReviewResult {
        private boolean blocked;
        private String processedContent;
        private String reason;
        private List<String> matchedWords;

        public ReviewResult(boolean blocked, String processedContent, String reason, List<String> matchedWords) {
            this.blocked = blocked;
            this.processedContent = processedContent;
            this.reason = reason;
            this.matchedWords = matchedWords;
        }

        public boolean isBlocked() {
            return blocked;
        }

        public String getProcessedContent() {
            return processedContent;
        }

        public String getReason() {
            return reason;
        }

        public List<String> getMatchedWords() {
            return matchedWords;
        }

        public static ReviewResult pass(String content) {
            return new ReviewResult(false, content, null, Collections.emptyList());
        }

        public static ReviewResult block(String reason, List<String> matchedWords) {
            return new ReviewResult(true, null, reason, matchedWords);
        }

        public static ReviewResult replace(String content, List<String> matchedWords) {
            return new ReviewResult(false, content, "已替换敏感词", matchedWords);
        }
    }

    /**
     * 审查内容
     *
     * @param content         待审查的内容
     * @param sensitiveWords  敏感词列表
     * @param action          处理动作: block, replace, warn
     * @return 审查结果
     */
    public ReviewResult review(String content, List<String> sensitiveWords, String action) {
        if (content == null || content.isEmpty()) {
            return ReviewResult.pass(content);
        }

        if (sensitiveWords == null || sensitiveWords.isEmpty()) {
            return ReviewResult.pass(content);
        }

        // 查找匹配的敏感词
        List<String> matchedWords = findMatchedWords(content, sensitiveWords);

        if (matchedWords.isEmpty()) {
            return ReviewResult.pass(content);
        }

        log.info("内容审查发现敏感词: {}", matchedWords);

        switch (action) {
            case "block":
                // 拦截
                return ReviewResult.block(
                    "您的发言可能涉及不适宜内容，请文明交流。",
                    matchedWords
                );

            case "replace":
                // 替换敏感词
                String processedContent = replaceSensitiveWords(content, matchedWords);
                return ReviewResult.replace(processedContent, matchedWords);

            case "warn":
                // 记录告警但放行
                log.warn("内容审查告警 - 敏感词: {}, 内容: {}", matchedWords, content.substring(0, Math.min(100, content.length())));
                return ReviewResult.pass(content);

            default:
                return ReviewResult.block("内容审查未通过", matchedWords);
        }
    }

    /**
     * 查找匹配的敏感词
     */
    private List<String> findMatchedWords(String content, List<String> sensitiveWords) {
        List<String> matched = new ArrayList<>();
        String lowerContent = content.toLowerCase();

        for (String word : sensitiveWords) {
            if (word == null || word.isEmpty()) continue;
            
            // 使用正则表达式进行不区分大小写的匹配
            Pattern pattern = Pattern.compile(Pattern.quote(word), Pattern.CASE_INSENSITIVE);
            if (pattern.matcher(content).find()) {
                matched.add(word);
            }
        }

        return matched;
    }

    /**
     * 替换敏感词为 ***
     */
    private String replaceSensitiveWords(String content, List<String> sensitiveWords) {
        String result = content;
        for (String word : sensitiveWords) {
            if (word == null || word.isEmpty()) continue;
            
            // 生成替换字符串
            String replacement = "*".repeat(word.length());
            
            // 不区分大小写替换
            Pattern pattern = Pattern.compile(Pattern.quote(word), Pattern.CASE_INSENSITIVE);
            result = pattern.matcher(result).replaceAll(replacement);
        }
        return result;
    }

    /**
     * 检查是否启用内容审查
     */
    public boolean isReviewEnabled(Map<String, Object> reviewConfig) {
        if (reviewConfig == null) return false;
        
        Object enabled = reviewConfig.get("enabled");
        return Boolean.TRUE.equals(enabled);
    }

    /**
     * 获取审查配置
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> getReviewConfig(Map<String, Object> metadata) {
        if (metadata == null) return Collections.emptyMap();
        
        Object reviewConfig = metadata.get("contentReview");
        if (reviewConfig instanceof Map) {
            return (Map<String, Object>) reviewConfig;
        }
        return Collections.emptyMap();
    }

    /**
     * 获取敏感词列表
     */
    @SuppressWarnings("unchecked")
    public List<String> getSensitiveWords(Map<String, Object> reviewConfig) {
        if (reviewConfig == null) return Collections.emptyList();
        
        Object words = reviewConfig.get("sensitiveWords");
        if (words instanceof List) {
            List<String> result = new ArrayList<>();
            for (Object word : (List<?>) words) {
                if (word != null) {
                    result.add(word.toString());
                }
            }
            return result;
        }
        return Collections.emptyList();
    }

    /**
     * 获取处理动作
     */
    public String getAction(Map<String, Object> reviewConfig) {
        if (reviewConfig == null) return "block";
        
        Object action = reviewConfig.get("action");
        return action != null ? action.toString() : "block";
    }

    /**
     * 是否审查用户输入
     */
    public boolean isInputReviewEnabled(Map<String, Object> reviewConfig) {
        if (reviewConfig == null) return true;
        
        Object enabled = reviewConfig.get("inputReview");
        return enabled == null || Boolean.TRUE.equals(enabled);
    }

    /**
     * 是否审查AI输出
     */
    public boolean isOutputReviewEnabled(Map<String, Object> reviewConfig) {
        if (reviewConfig == null) return true;
        
        Object enabled = reviewConfig.get("outputReview");
        return enabled == null || Boolean.TRUE.equals(enabled);
    }
}
