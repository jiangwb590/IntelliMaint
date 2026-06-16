package com.llmops.knowledge.rag.retrieval;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class QueryRewriter {

    private final ChatModel chatModel;

    private static final String REWRITE_PROMPT = """
            你是一个工业设备维修知识检索专家。请将用户的口语化查询改写为更适合知识库检索的标准化查询。
            
            规则：
            1. 保留关键技术术语（设备型号、故障类型、部件名称）
            2. 去除口语化表述，转为技术描述
            3. 如果查询涉及故障，添加"故障"、"异常"等关键词
            4. 返回改写后的查询，不要添加任何解释
            
            用户查询: %s
            改写后的查询:""";

    public String rewrite(String originalQuery) {
        try {
            String prompt = String.format(REWRITE_PROMPT, originalQuery);
            var response = chatModel.call(new Prompt(new UserMessage(prompt)));
            String rewritten = response.getResult().getOutput().getText();
            if (rewritten != null && !rewritten.isBlank()) {
                log.debug("Query rewritten: '{}' -> '{}'", originalQuery, rewritten.trim());
                return rewritten.trim();
            }
        } catch (Exception e) {
            log.warn("Query rewrite failed, using original: {}", e.getMessage());
        }
        return originalQuery;
    }
}
