package com.llmops.workflow.engine.node;

import com.llmops.workflow.dto.WorkflowNode;
import com.llmops.workflow.engine.ExecutionContext;
import com.llmops.workflow.engine.NodeExecutionResult;
import com.llmops.workflow.engine.NodeExecutor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class ProcessKnowledgeSearchNodeExecutor implements NodeExecutor {

 private final RestTemplate restTemplate;

 @Override
 public String getNodeType() {
 return "process_knowledge";
 }

 @Override
 public NodeExecutionResult execute(WorkflowNode node, ExecutionContext context) {
 try {
 Map<String, Object> config = node.getConfig() != null ? node.getConfig() : new HashMap<>();
 String processDocumentId = (String) config.get("processDocumentId");
 Integer topK = config.get("topK") instanceof Number ? ((Number) config.get("topK")).intValue() :5;
 String searchType = (String) config.getOrDefault("searchType", "hybrid");

 String query = resolveQuery(node, context);
 if (query == null || query.isBlank()) {
 return NodeExecutionResult.builder().success(false).errorMessage("工艺检索查询内容不能为空").build();
 }

 String workspaceId = resolveWorkspaceId(context);
 if (workspaceId == null || workspaceId.isBlank()) {
 workspaceId = "00000000-0000-0000-0000-000000000001";
 }

 List<Map<String, Object>> results = searchProcessKnowledge(workspaceId, processDocumentId, query, topK, searchType);

 Map<String, Object> outputs = new HashMap<>();
 outputs.put("results", results);
 outputs.put("resultCount", results.size());
 outputs.put("context", buildContext(results));

 return NodeExecutionResult.builder().success(true).outputs(outputs).build();
 } catch (Exception e) {
 log.error("工艺知识检索节点执行失败", e);
 return NodeExecutionResult.builder().success(false).errorMessage(e.getMessage()).build();
 }
 }

 private String resolveQuery(WorkflowNode node, ExecutionContext context) {
 if (node.getInputs() != null) {
 for (var entry : node.getInputs().entrySet()) {
 var inputDef = entry.getValue();
 if (inputDef.getSource() != null) {
 Object value = context.getVariable(inputDef.getSource());
 if (value != null && !value.toString().isBlank()) {
 return value.toString();
 }
 }
 }
 }
 Object query = context.getVariable("query");
 return query == null ? null : query.toString();
 }

 private String resolveWorkspaceId(ExecutionContext context) {
 Object ws = context.getVariable("workspaceId");
 if (ws != null) return ws.toString();
 Object ws2 = context.getVariable("workspace_id");
 return ws2 == null ? null : ws2.toString();
 }

 @SuppressWarnings("unchecked")
 private List<Map<String, Object>> searchProcessKnowledge(String workspaceId,
 String processDocumentId,
 String query,
 Integer topK,
 String searchType) {
 Map<String, Object> request = new HashMap<>();
 request.put("query", query);
 request.put("topK", topK);
 request.put("searchType", searchType);
 if (processDocumentId != null && !processDocumentId.isBlank()) {
 request.put("processDocumentId", processDocumentId);
 }

 HttpHeaders headers = new HttpHeaders();
 headers.setContentType(MediaType.APPLICATION_JSON);
 headers.set("X-Workspace-Id", workspaceId);

 String url = "http://localhost:8084/process-knowledge/rag-search";
 Map<String, Object> response = restTemplate.postForObject(url, new HttpEntity<>(request, headers), Map.class);

 if (response != null && response.containsKey("data") && response.get("data") instanceof List) {
 return (List<Map<String, Object>>) response.get("data");
 }
 return List.of();
 }

 private String buildContext(List<Map<String, Object>> results) {
 StringBuilder sb = new StringBuilder();
 for (int i =0; i < results.size(); i++) {
 Map<String, Object> r = results.get(i);
 sb.append("[").append(i +1).append("] ")
 .append(r.getOrDefault("content", ""))
 .append("\n\n");
 }
 return sb.toString().trim();
 }
}
