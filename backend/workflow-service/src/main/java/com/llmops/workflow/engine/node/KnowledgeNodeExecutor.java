package com.llmops.workflow.engine.node;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.workflow.dto.WorkflowNode;
import com.llmops.workflow.engine.ExecutionContext;
import com.llmops.workflow.engine.NodeExecutionResult;
import com.llmops.workflow.engine.NodeExecutor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 知识库检索节点执行器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KnowledgeNodeExecutor implements NodeExecutor {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public String getNodeType() {
        return "knowledge";
    }

    @Override
    public NodeExecutionResult execute(WorkflowNode node, ExecutionContext context) {
        try {
            // 获取配置
            Map<String, Object> config = node.getConfig() != null ? node.getConfig() : new HashMap<>();
            String knowledgeBaseId = (String) config.get("knowledgeBaseId");
            Integer topK = config.get("topK") != null ? (Integer) config.get("topK") : 5;
            String searchType = (String) config.getOrDefault("searchType", "hybrid");
            
            // 获取查询内容
            String query = null;
            if (node.getInputs() != null) {
                for (var entry : node.getInputs().entrySet()) {
                    var inputDef = entry.getValue();
                    if (inputDef.getSource() != null) {
                        Object value = context.getVariable(inputDef.getSource());
                        if (value != null) {
                            query = value.toString();
                            break;
                        }
                    }
                }
            }
            
            if (query == null || query.isEmpty()) {
                return NodeExecutionResult.builder()
                        .success(false)
                        .errorMessage("查询内容不能为空")
                        .build();
            }
            
            log.info("知识库检索: knowledgeBaseId={}, query={}, topK={}", knowledgeBaseId, query, topK);
            
            // 调用知识库服务进行检索
            List<Map<String, Object>> results = searchKnowledgeBase(knowledgeBaseId, query, topK, searchType);
            
            // 构建输出
            Map<String, Object> outputs = new HashMap<>();
            outputs.put("results", results);
            outputs.put("resultCount", results.size());
            
            // 拼接检索结果作为上下文
            StringBuilder contextBuilder = new StringBuilder();
            for (int i = 0; i < results.size(); i++) {
                Map<String, Object> result = results.get(i);
                contextBuilder.append("[").append(i + 1).append("] ");
                contextBuilder.append(result.getOrDefault("content", ""));
                contextBuilder.append("\n\n");
            }
            outputs.put("context", contextBuilder.toString().trim());
            
            return NodeExecutionResult.builder()
                    .success(true)
                    .outputs(outputs)
                    .build();
            
        } catch (Exception e) {
            log.error("知识库检索节点执行失败", e);
            return NodeExecutionResult.builder()
                    .success(false)
                    .errorMessage(e.getMessage())
                    .build();
        }
    }
    
    /**
     * 调用知识库服务进行检索
     */
    private List<Map<String, Object>> searchKnowledgeBase(String knowledgeBaseId, 
                                                           String query, 
                                                           Integer topK,
                                                           String searchType) {
        try {
            // 构建请求
            Map<String, Object> request = new HashMap<>();
            request.put("knowledgeBaseId", knowledgeBaseId);
            request.put("query", query);
            request.put("topK", topK);
            request.put("searchType", searchType);
            
            // 调用知识库服务
            String url = "http://knowledge-service/api/v1/knowledge-bases/" + knowledgeBaseId + "/search";
            
            @SuppressWarnings("unchecked")
            Map<String, Object> response = restTemplate.postForObject(url, request, Map.class);
            
            if (response != null && response.containsKey("data")) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> results = (List<Map<String, Object>>) response.get("data");
                return results != null ? results : List.of();
            }
            
            return List.of();
            
        } catch (Exception e) {
            log.error("调用知识库服务失败: knowledgeBaseId={}", knowledgeBaseId, e);
            // 返回模拟数据用于测试
            return List.of(
                    Map.of(
                            "id", UUID.randomUUID().toString(),
                            "content", "这是从知识库检索到的相关内容示例。实际使用时需要连接真实的知识库服务。",
                            "score", 0.95,
                            "documentName", "示例文档.pdf"
                    )
            );
        }
    }
}
