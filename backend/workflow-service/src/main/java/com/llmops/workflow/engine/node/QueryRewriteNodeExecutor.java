package com.llmops.workflow.engine.node;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.workflow.dto.WorkflowNode;
import com.llmops.workflow.engine.ExecutionContext;
import com.llmops.workflow.engine.NodeExecutionResult;
import com.llmops.workflow.engine.NodeExecutor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.*;

/**
 * 查询改写节点执行器
 * 使用 LLM 对用户查询进行改写和扩展，提高检索效果
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class QueryRewriteNodeExecutor implements NodeExecutor {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    
    @Value("${services.ai-service.url:http://ai-service}")
    private String aiServiceUrl;

    @Override
    public String getNodeType() {
        return "query_rewrite";
    }

    @Override
    public NodeExecutionResult execute(WorkflowNode node, ExecutionContext context) {
        log.info("===== 查询改写节点开始执行 =====");
        
        Map<String, Object> config = node.getConfig() != null ? node.getConfig() : new HashMap<>();
        
        try {
            // 获取输入查询
            String query = extractInputQuery(node, context);
            if (query == null || query.trim().isEmpty()) {
                return NodeExecutionResult.builder()
                        .success(false)
                        .errorMessage("查询内容不能为空")
                        .build();
            }
            
            // 获取改写配置
            String rewriteType = (String) config.getOrDefault("rewriteType", "expand"); // expand, simplify, multi
            String model = (String) config.getOrDefault("model", "qwen-max");
            Integer count = config.get("count") != null ? ((Number) config.get("count")).intValue() : 3;
            
            log.info("查询改写: query={}, type={}, model={}", query, rewriteType, model);
            
            // 执行改写
            Map<String, Object> outputs = new HashMap<>();
            
            switch (rewriteType) {
                case "expand":
                    // 查询扩展：生成语义相关的多个查询
                    outputs = expandQuery(query, model, count);
                    break;
                case "simplify":
                    // 查询简化：提取核心关键词
                    outputs = simplifyQuery(query, model);
                    break;
                case "multi":
                    // 多角度查询：从不同角度生成查询
                    outputs = multiQuery(query, model, count);
                    break;
                default:
                    outputs.put("rewrittenQuery", query);
                    outputs.put("originalQuery", query);
            }
            
            log.info("查询改写完成: original={}, rewritten={}", query, outputs.get("rewrittenQuery"));
            
            return NodeExecutionResult.builder()
                    .success(true)
                    .outputs(outputs)
                    .build();
                    
        } catch (Exception e) {
            log.error("查询改写节点执行失败", e);
            return NodeExecutionResult.builder()
                    .success(false)
                    .errorMessage("查询改写失败: " + e.getMessage())
                    .build();
        }
    }
    
    /**
     * 提取输入查询
     */
    private String extractInputQuery(WorkflowNode node, ExecutionContext context) {
        // 从输入配置中获取
        if (node.getInputs() != null) {
            Object querySource = node.getInputs().get("query");
            if (querySource != null) {
                return resolveValue(querySource, context);
            }
        }
        
        // 尝试从上下文获取
        Object query = context.getVariable("query");
        if (query == null) {
            query = context.getVariable("userQuery");
        }
        
        return query != null ? query.toString() : null;
    }
    
    /**
     * 解析值
     */
    private String resolveValue(Object value, ExecutionContext context) {
        if (value == null) return null;
        
        String str = value.toString();
        if (str.startsWith("{{") && str.endsWith("}}")) {
            String varName = str.substring(2, str.length() - 2).trim();
            Object resolved = context.getVariable(varName);
            return resolved != null ? resolved.toString() : null;
        }
        
        return str;
    }
    
    /**
     * 查询扩展
     */
    private Map<String, Object> expandQuery(String query, String model, int count) {
        try {
            String prompt = buildExpandPrompt(query, count);
            String response = callLLM(prompt, model);
            
            // 解析响应
            List<String> expandedQueries = parseQueryList(response);
            
            Map<String, Object> outputs = new HashMap<>();
            outputs.put("originalQuery", query);
            outputs.put("rewrittenQuery", expandedQueries.isEmpty() ? query : expandedQueries.get(0));
            outputs.put("expandedQueries", expandedQueries);
            
            return outputs;
            
        } catch (Exception e) {
            log.warn("查询扩展失败，返回原始查询: {}", e.getMessage());
            return Map.of(
                    "originalQuery", query,
                    "rewrittenQuery", query,
                    "expandedQueries", List.of(query)
            );
        }
    }
    
    /**
     * 查询简化
     */
    private Map<String, Object> simplifyQuery(String query, String model) {
        try {
            String prompt = buildSimplifyPrompt(query);
            String response = callLLM(prompt, model);
            
            // 提取关键词
            List<String> keywords = parseKeywords(response);
            
            Map<String, Object> outputs = new HashMap<>();
            outputs.put("originalQuery", query);
            outputs.put("rewrittenQuery", String.join(" ", keywords));
            outputs.put("keywords", keywords);
            
            return outputs;
            
        } catch (Exception e) {
            log.warn("查询简化失败，返回原始查询: {}", e.getMessage());
            return Map.of(
                    "originalQuery", query,
                    "rewrittenQuery", query,
                    "keywords", List.of(query)
            );
        }
    }
    
    /**
     * 多角度查询
     */
    private Map<String, Object> multiQuery(String query, String model, int count) {
        try {
            String prompt = buildMultiQueryPrompt(query, count);
            String response = callLLM(prompt, model);
            
            // 解析多角度查询
            List<String> multiQueries = parseQueryList(response);
            
            Map<String, Object> outputs = new HashMap<>();
            outputs.put("originalQuery", query);
            outputs.put("rewrittenQuery", query);
            outputs.put("multiQueries", multiQueries);
            
            return outputs;
            
        } catch (Exception e) {
            log.warn("多角度查询生成失败，返回原始查询: {}", e.getMessage());
            return Map.of(
                    "originalQuery", query,
                    "rewrittenQuery", query,
                    "multiQueries", List.of(query)
            );
        }
    }
    
    /**
     * 构建扩展提示词
     */
    private String buildExpandPrompt(String query, int count) {
        return String.format("""
            请将以下查询扩展为 %d 个语义相关但表述不同的查询，以提高文档检索的覆盖率。
            要求：
            1. 保持原始查询的核心意图
            2. 使用不同的同义词和表达方式
            3. 每个查询单独一行，不要编号
            
            原始查询：%s
            
            扩展查询：
            """, count, query);
    }
    
    /**
     * 构建简化提示词
     */
    private String buildSimplifyPrompt(String query) {
        return String.format("""
            请从以下查询中提取核心关键词，用空格分隔。
            只返回关键词，不要其他内容。
            
            查询：%s
            
            关键词：
            """, query);
    }
    
    /**
     * 构建多角度查询提示词
     */
    private String buildMultiQueryPrompt(String query, int count) {
        return String.format("""
            请从不同角度生成 %d 个与以下查询相关的搜索查询。
            要求：
            1. 从用户意图、问题类型、相关概念等不同角度生成
            2. 每个查询独立成行，不要编号
            
            原始查询：%s
            
            多角度查询：
            """, count, query);
    }
    
    /**
     * 调用 LLM
     */
    private String callLLM(String prompt, String model) {
        try {
            Map<String, Object> request = new HashMap<>();
            request.put("model", model);
            request.put("messages", List.of(
                    Map.of("role", "user", "content", prompt)
            ));
            request.put("temperature", 0.3);
            request.put("maxTokens", 500);
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, headers);
            
            @SuppressWarnings("unchecked")
            Map<String, Object> response = restTemplate.postForObject(
                    aiServiceUrl + "/api/v1/ai/chat",
                    entity,
                    Map.class
            );
            
            if (response != null && response.containsKey("data")) {
                @SuppressWarnings("unchecked")
                Map<String, Object> data = (Map<String, Object>) response.get("data");
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> choices = (List<Map<String, Object>>) data.get("choices");
                if (choices != null && !choices.isEmpty()) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
                    return (String) message.get("content");
                }
            }
            
            return null;
            
        } catch (Exception e) {
            log.error("调用 LLM 失败", e);
            return null;
        }
    }
    
    /**
     * 解析查询列表
     */
    private List<String> parseQueryList(String response) {
        if (response == null || response.isEmpty()) {
            return List.of();
        }
        
        List<String> queries = new ArrayList<>();
        for (String line : response.split("\n")) {
            line = line.trim();
            // 移除编号
            line = line.replaceAll("^\\d+[.、]\\s*", "");
            if (!line.isEmpty()) {
                queries.add(line);
            }
        }
        
        return queries;
    }
    
    /**
     * 解析关键词
     */
    private List<String> parseKeywords(String response) {
        if (response == null || response.isEmpty()) {
            return List.of();
        }
        
        return Arrays.asList(response.trim().split("\\s+"));
    }
}
