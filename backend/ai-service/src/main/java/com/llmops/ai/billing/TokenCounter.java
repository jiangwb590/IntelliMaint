package com.llmops.ai.billing;

import org.springframework.stereotype.Component;

@Component
public class TokenCounter {

    public int countTokens(String text, String model) {
        // 简化的 Token 计数
        // 实际应该使用对应模型的 tokenizer
        // 中文：1个字符约等于1.5个token
        // 英文：1个单词约等于1.3个token

        int chineseChars = countChineseChars(text);
        int englishWords = countEnglishWords(text);

        return (int) (chineseChars * 1.5 + englishWords * 1.3);
    }

    private int countChineseChars(String text) {
        int count = 0;
        for (char c : text.toCharArray()) {
            if (Character.UnicodeBlock.of(c) == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS) {
                count++;
            }
        }
        return count;
    }

    private int countEnglishWords(String text) {
        String[] words = text.split("\\s+");
        int count = 0;
        for (String word : words) {
            if (word.matches("[a-zA-Z]+")) {
                count++;
            }
        }
        return count;
    }
}
