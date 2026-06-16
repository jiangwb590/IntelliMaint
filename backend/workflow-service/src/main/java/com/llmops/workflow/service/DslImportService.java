package com.llmops.workflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.workflow.dto.CreateWorkflowRequest;
import com.llmops.workflow.dto.WorkflowDefinition;
import com.llmops.workflow.dto.WorkflowDTO;
import com.llmops.workflow.dto.WorkflowEdge;
import com.llmops.workflow.dto.WorkflowNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * 工作流 DSL 导入服务
 * 从 DSL JSON 格式导入工作流定义
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DslImportService {

    private final ObjectMapper objectMapper;
    private final WorkflowService workflowService;

    /**
     * 从 DSL 字符串导入工作流
     * @param dslJson DSL JSON 字符串
     * @param userId 用户ID
     * @param customName 自定义名称（可选，覆盖 DSL 中的名称）
     */
    @Transactional
    @SuppressWarnings("unchecked")
    public WorkflowDTO importFromDsl(String dslJson, UUID userId, String customName) {
        try {
            // 解析 JSON
            Map<String, Object> dsl = objectMapper.readValue(dslJson, Map.class);
            
            // 验证 DSL 格式
            validateDsl(dsl);
            
            // 提取工作流信息
            Map<String, Object> workflowInfo = (Map<String, Object>) dsl.get("workflow");
            String name = customName != null ? customName : (String) workflowInfo.get("name");
            String description = (String) workflowInfo.get("description");
            
            // 如果名称为空，使用默认名称
            if (name == null || name.trim().isEmpty()) {
                name = "导入的工作流 " + System.currentTimeMillis();
            }
            
            // 创建工作流
            CreateWorkflowRequest request = new CreateWorkflowRequest();
            request.setName(name);
            request.setDescription(description);
            
            WorkflowDTO workflow = workflowService.createWorkflow(request, userId);
            log.info("创建工作流成功: {} ({})", name, workflow.getId());
            
            // 构建工作流定义
            WorkflowDefinition definition = new WorkflowDefinition();
            
            // 解析节点
            List<Map<String, Object>> nodesData = (List<Map<String, Object>>) dsl.get("nodes");
            List<WorkflowNode> nodes = new ArrayList<>();
            if (nodesData != null) {
                for (Map<String, Object> nodeData : nodesData) {
                    nodes.add(parseNode(nodeData));
                }
            }
            definition.setNodes(nodes);
            
            // 解析边
            List<Map<String, Object>> edgesData = (List<Map<String, Object>>) dsl.get("edges");
            List<WorkflowEdge> edges = new ArrayList<>();
            if (edgesData != null) {
                for (Map<String, Object> edgeData : edgesData) {
                    edges.add(parseEdge(edgeData));
                }
            }
            definition.setEdges(edges);
            
            // 解析变量
            if (workflowInfo != null) {
                Map<String, Object> variablesRaw = (Map<String, Object>) workflowInfo.get("variables");
                if (variablesRaw != null) {
                    Map<String, WorkflowDefinition.VariableDefinition> variables = new LinkedHashMap<>();
                    for (Map.Entry<String, Object> entry : variablesRaw.entrySet()) {
                        if (entry.getValue() instanceof Map) {
                            Map<String, Object> varData = (Map<String, Object>) entry.getValue();
                            WorkflowDefinition.VariableDefinition varDef = new WorkflowDefinition.VariableDefinition();
                            varDef.setName((String) varData.get("name"));
                            varDef.setType((String) varData.get("type"));
                            varDef.setDescription((String) varData.get("description"));
                            varDef.setDefaultValue(varData.get("defaultValue"));
                            varDef.setRequired((Boolean) varData.get("required"));
                            variables.put(entry.getKey(), varDef);
                        }
                    }
                    definition.setVariables(variables);
                }
            }
            
            // 保存工作流定义
            workflowService.updateWorkflowDefinition(workflow.getId(), definition, userId);
            log.info("工作流定义导入成功，节点数: {}, 边数: {}", nodes.size(), edges.size());
            
            // 返回更新后的工作流
            return workflowService.getWorkflow(workflow.getId());
            
        } catch (Exception e) {
            log.error("导入工作流 DSL 失败", e);
            throw new RuntimeException("导入工作流 DSL 失败: " + e.getMessage(), e);
        }
    }

    /**
     * 验证 DSL 格式
     */
    @SuppressWarnings("unchecked")
    private void validateDsl(Map<String, Object> dsl) {
        // 检查基本字段
        if (!dsl.containsKey("nodes")) {
            throw new IllegalArgumentException("无效的 DSL 格式：缺少 nodes 字段");
        }
        
        // 检查工作流信息
        Map<String, Object> workflowInfo = (Map<String, Object>) dsl.get("workflow");
        if (workflowInfo == null && !dsl.containsKey("name")) {
            // 兼容没有 workflow 包装的简化格式
            log.warn("DSL 缺少 workflow 字段，使用简化格式解析");
        }
        
        // 检查版本兼容性（可选）
        String version = (String) dsl.get("version");
        if (version != null && !isVersionSupported(version)) {
            log.warn("DSL 版本 {} 可能不兼容当前系统版本", version);
        }
    }

    /**
     * 检查版本是否支持
     */
    private boolean isVersionSupported(String version) {
        // 目前只支持 1.x 版本
        return version.startsWith("1.");
    }

    /**
     * 解析节点
     */
    @SuppressWarnings("unchecked")
    private WorkflowNode parseNode(Map<String, Object> nodeData) {
        WorkflowNode node = new WorkflowNode();
        
        // 必填字段
        node.setId((String) nodeData.get("id"));
        node.setType((String) nodeData.get("type"));
        node.setName((String) nodeData.get("name"));
        
        // 可选字段
        node.setDescription((String) nodeData.get("description"));
        
        // 位置信息
        Map<String, Object> positionData = (Map<String, Object>) nodeData.get("position");
        if (positionData != null) {
            WorkflowNode.Position position = new WorkflowNode.Position();
            Object x = positionData.get("x");
            Object y = positionData.get("y");
            position.setX(x instanceof Number ? ((Number) x).doubleValue() : 0.0);
            position.setY(y instanceof Number ? ((Number) y).doubleValue() : 0.0);
            node.setPosition(position);
        }
        
        // 配置
        Map<String, Object> config = (Map<String, Object>) nodeData.get("config");
        node.setConfig(config);
        
        // 数据（包含 data.config）
        Map<String, Object> data = (Map<String, Object>) nodeData.get("data");
        node.setData(data);
        
        // 输入定义
        Map<String, Object> inputsData = (Map<String, Object>) nodeData.get("inputs");
        if (inputsData != null) {
            Map<String, WorkflowNode.InputDefinition> inputs = new LinkedHashMap<>();
            for (Map.Entry<String, Object> entry : inputsData.entrySet()) {
                if (entry.getValue() instanceof Map) {
                    Map<String, Object> inputDef = (Map<String, Object>) entry.getValue();
                    WorkflowNode.InputDefinition def = new WorkflowNode.InputDefinition();
                    def.setName((String) inputDef.get("name"));
                    def.setType((String) inputDef.get("type"));
                    def.setDescription((String) inputDef.get("description"));
                    def.setDefaultValue(inputDef.get("defaultValue"));
                    def.setSource((String) inputDef.get("source"));
                    def.setRequired((Boolean) inputDef.get("required"));
                    inputs.put(entry.getKey(), def);
                }
            }
            node.setInputs(inputs);
        }
        
        // 输出定义
        Map<String, Object> outputsData = (Map<String, Object>) nodeData.get("outputs");
        if (outputsData != null) {
            Map<String, WorkflowNode.OutputDefinition> outputs = new LinkedHashMap<>();
            for (Map.Entry<String, Object> entry : outputsData.entrySet()) {
                if (entry.getValue() instanceof Map) {
                    Map<String, Object> outputDef = (Map<String, Object>) entry.getValue();
                    WorkflowNode.OutputDefinition def = new WorkflowNode.OutputDefinition();
                    def.setName((String) outputDef.get("name"));
                    def.setType((String) outputDef.get("type"));
                    def.setDescription((String) outputDef.get("description"));
                    outputs.put(entry.getKey(), def);
                }
            }
            node.setOutputs(outputs);
        }
        
        // 生成缺失的 ID
        if (node.getId() == null || node.getId().isEmpty()) {
            node.setId("node_" + UUID.randomUUID().toString().substring(0, 8));
        }
        
        return node;
    }

    /**
     * 解析边
     */
    @SuppressWarnings("unchecked")
    private WorkflowEdge parseEdge(Map<String, Object> edgeData) {
        WorkflowEdge edge = new WorkflowEdge();
        
        edge.setId((String) edgeData.get("id"));
        edge.setSource((String) edgeData.get("source"));
        edge.setTarget((String) edgeData.get("target"));
        edge.setSourceHandle((String) edgeData.get("sourceHandle"));
        edge.setTargetHandle((String) edgeData.get("targetHandle"));
        edge.setCondition((String) edgeData.get("condition"));
        edge.setType((String) edgeData.getOrDefault("type", "default"));
        
        // 生成缺失的 ID
        if (edge.getId() == null || edge.getId().isEmpty()) {
            edge.setId("edge_" + UUID.randomUUID().toString().substring(0, 8));
        }
        
        return edge;
    }

    /**
     * 验证 DSL 是否有效
     */
    public boolean isValidDsl(String dslJson) {
        try {
            Map<String, Object> dsl = objectMapper.readValue(dslJson, Map.class);
            return dsl.containsKey("nodes");
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 从 DSL 获取工作流名称
     */
    @SuppressWarnings("unchecked")
    public String getWorkflowNameFromDsl(String dslJson) {
        try {
            Map<String, Object> dsl = objectMapper.readValue(dslJson, Map.class);
            Map<String, Object> workflowInfo = (Map<String, Object>) dsl.get("workflow");
            if (workflowInfo != null) {
                return (String) workflowInfo.get("name");
            }
            return (String) dsl.get("name");
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 从 DSL 获取工作流描述
     */
    @SuppressWarnings("unchecked")
    public String getWorkflowDescriptionFromDsl(String dslJson) {
        try {
            Map<String, Object> dsl = objectMapper.readValue(dslJson, Map.class);
            Map<String, Object> workflowInfo = (Map<String, Object>) dsl.get("workflow");
            if (workflowInfo != null) {
                return (String) workflowInfo.get("description");
            }
            return (String) dsl.get("description");
        } catch (Exception e) {
            return null;
        }
    }
}
