package com.llmops.workflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.llmops.workflow.dto.WorkflowDefinition;
import com.llmops.workflow.dto.WorkflowDTO;
import com.llmops.workflow.dto.WorkflowEdge;
import com.llmops.workflow.dto.WorkflowNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * 工作流 DSL 导出服务
 * 将工作流定义导出为 DSL JSON 格式
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DslExportService {

    private final ObjectMapper objectMapper;
    private final WorkflowService workflowService;

    /**
     * DSL 版本号
     */
    private static final String DSL_VERSION = "1.0";
    private static final String DSL_FORMAT = "llmops-workflow-dsl";

    /**
     * 导出工作流为 DSL 格式
     */
    public String exportToDsl(UUID workflowId) {
        WorkflowDTO workflow = workflowService.getWorkflow(workflowId);
        if (workflow == null) {
            throw new IllegalArgumentException("工作流不存在: " + workflowId);
        }

        return exportToDsl(workflow);
    }

    /**
     * 导出工作流为 DSL 格式
     */
    public String exportToDsl(WorkflowDTO workflow) {
        try {
            Map<String, Object> dsl = new LinkedHashMap<>();
            
            // DSL 元信息
            dsl.put("version", DSL_VERSION);
            dsl.put("format", DSL_FORMAT);
            dsl.put("exportedAt", new Date().toString());
            
            // 工作流基本信息
            Map<String, Object> workflowInfo = new LinkedHashMap<>();
            workflowInfo.put("name", workflow.getName());
            workflowInfo.put("description", workflow.getDescription());
            
            dsl.put("workflow", workflowInfo);

            // 节点列表
            List<Map<String, Object>> nodesList = new ArrayList<>();
            WorkflowDefinition definition = workflow.getDefinition();
            if (definition != null && definition.getNodes() != null) {
                for (WorkflowNode node : definition.getNodes()) {
                    nodesList.add(convertNodeToDsl(node));
                }
            }
            dsl.put("nodes", nodesList);

            // 边列表
            List<Map<String, Object>> edgesList = new ArrayList<>();
            if (definition != null && definition.getEdges() != null) {
                for (WorkflowEdge edge : definition.getEdges()) {
                    edgesList.add(convertEdgeToDsl(edge));
                }
            }
            dsl.put("edges", edgesList);

            // 格式化输出
            ObjectMapper prettyPrinter = objectMapper.copy()
                    .enable(SerializationFeature.INDENT_OUTPUT);
            return prettyPrinter.writeValueAsString(dsl);
            
        } catch (Exception e) {
            log.error("导出工作流 DSL 失败", e);
            throw new RuntimeException("导出工作流 DSL 失败: " + e.getMessage(), e);
        }
    }

    /**
     * 转换节点为 DSL 格式
     */
    private Map<String, Object> convertNodeToDsl(WorkflowNode node) {
        Map<String, Object> dslNode = new LinkedHashMap<>();
        
        dslNode.put("id", node.getId());
        dslNode.put("type", node.getType());
        dslNode.put("name", node.getName());
        
        // 可选字段
        if (node.getDescription() != null && !node.getDescription().isEmpty()) {
            dslNode.put("description", node.getDescription());
        }
        
        // 位置信息
        if (node.getPosition() != null) {
            Map<String, Object> position = new LinkedHashMap<>();
            position.put("x", node.getPosition().getX());
            position.put("y", node.getPosition().getY());
            dslNode.put("position", position);
        }
        
        // 节点配置
        if (node.getConfig() != null && !node.getConfig().isEmpty()) {
            // 对敏感信息进行脱敏处理
            Map<String, Object> sanitizedConfig = sanitizeConfig(node.getConfig(), node.getType());
            dslNode.put("config", sanitizedConfig);
        }
        
        // 节点数据（包含 data.config）
        if (node.getData() != null && !node.getData().isEmpty()) {
            Map<String, Object> sanitizedData = new LinkedHashMap<>();
            for (Map.Entry<String, Object> entry : node.getData().entrySet()) {
                String key = entry.getKey();
                Object value = entry.getValue();
                if ("config".equals(key) && value instanceof Map) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> dataConfig = (Map<String, Object>) value;
                    sanitizedData.put(key, sanitizeConfig(dataConfig, node.getType()));
                } else {
                    sanitizedData.put(key, value);
                }
            }
            dslNode.put("data", sanitizedData);
        }
        
        // 输入定义
        if (node.getInputs() != null && !node.getInputs().isEmpty()) {
            dslNode.put("inputs", node.getInputs());
        }
        
        // 输出定义
        if (node.getOutputs() != null && !node.getOutputs().isEmpty()) {
            dslNode.put("outputs", node.getOutputs());
        }
        
        return dslNode;
    }

    /**
     * 转换边为 DSL 格式
     */
    private Map<String, Object> convertEdgeToDsl(WorkflowEdge edge) {
        Map<String, Object> dslEdge = new LinkedHashMap<>();
        
        dslEdge.put("id", edge.getId());
        dslEdge.put("source", edge.getSource());
        dslEdge.put("target", edge.getTarget());
        
        // 可选字段
        if (edge.getSourceHandle() != null) {
            dslEdge.put("sourceHandle", edge.getSourceHandle());
        }
        if (edge.getTargetHandle() != null) {
            dslEdge.put("targetHandle", edge.getTargetHandle());
        }
        if (edge.getCondition() != null) {
            dslEdge.put("condition", edge.getCondition());
        }
        if (!"default".equals(edge.getType())) {
            dslEdge.put("type", edge.getType());
        }
        
        return dslEdge;
    }

    /**
     * 对配置中的敏感信息进行脱敏
     */
    private Map<String, Object> sanitizeConfig(Map<String, Object> config, String nodeType) {
        Map<String, Object> sanitized = new LinkedHashMap<>(config);
        
        // 需要脱敏的敏感字段
        List<String> sensitiveKeys = Arrays.asList(
                "apiKey", "api_key", "password", "secret", "token",
                "authorization", "credential"
        );
        
        for (String key : sensitiveKeys) {
            if (sanitized.containsKey(key)) {
                sanitized.put(key, "***REDACTED***");
            }
        }
        
        // 递归处理嵌套 Map
        for (Map.Entry<String, Object> entry : sanitized.entrySet()) {
            if (entry.getValue() instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> nested = (Map<String, Object>) entry.getValue();
                sanitized.put(entry.getKey(), sanitizeConfig(nested, nodeType));
            }
        }
        
        return sanitized;
    }

    /**
     * 提取环境配置信息
     */
    private Map<String, Object> extractEnvConfig(WorkflowDefinition definition) {
        Map<String, Object> envConfig = new LinkedHashMap<>();
        
        Set<String> requiredModels = new HashSet<>();
        Set<String> requiredTools = new HashSet<>();
        Set<String> requiredKnowledgeBases = new HashSet<>();
        
        if (definition.getNodes() != null) {
            for (WorkflowNode node : definition.getNodes()) {
                Map<String, Object> config = node.getConfig();
                if (config == null && node.getData() != null) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> dataConfig = (Map<String, Object>) node.getData().get("config");
                    config = dataConfig;
                }
                
                if (config != null) {
                    // 收集使用的模型
                    if ("llm".equals(node.getType()) && config.containsKey("model")) {
                        requiredModels.add((String) config.get("model"));
                    }
                    
                    // 收集使用的工具
                    if ("tool".equals(node.getType()) && config.containsKey("toolId")) {
                        requiredTools.add((String) config.get("toolId"));
                    }
                    
                    // 收集使用的知识库
                    if ("knowledge".equals(node.getType()) && config.containsKey("knowledgeBaseId")) {
                        requiredKnowledgeBases.add((String) config.get("knowledgeBaseId"));
                    }
                }
            }
        }
        
        if (!requiredModels.isEmpty()) {
            envConfig.put("requiredModels", new ArrayList<>(requiredModels));
        }
        if (!requiredTools.isEmpty()) {
            envConfig.put("requiredTools", new ArrayList<>(requiredTools));
        }
        if (!requiredKnowledgeBases.isEmpty()) {
            envConfig.put("requiredKnowledgeBases", new ArrayList<>(requiredKnowledgeBases));
        }
        
        return envConfig;
    }
}
