package com.llmops.workflow.agent.fault;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.workflow.feign.KnowledgeServiceClient;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
public class DiagnosisTools {

    private final KnowledgeServiceClient knowledgeServiceClient;
    private final ObjectMapper objectMapper;

    @Getter
    private final ToolCallback[] allTools;

    public DiagnosisTools(KnowledgeServiceClient knowledgeServiceClient, ObjectMapper objectMapper) {
        this.knowledgeServiceClient = knowledgeServiceClient;
        this.objectMapper = objectMapper;
        this.allTools = MethodToolCallbackProvider.builder().toolObjects(this).build().getToolCallbacks();
    }

    @Tool(description = "查询设备的历史运行数据和故障记录，返回设备近期故障历史和维护记录")
    public String queryEquipmentHistory(
            @ToolParam(description = "设备ID") String equipmentId) {
        try {
            var result = knowledgeServiceClient.getEquipmentFaults(equipmentId);
            if (result != null && result.isSuccess() && result.getData() != null) {
                return objectMapper.writeValueAsString(result.getData());
            }
            return "未找到设备历史记录";
        } catch (Exception e) {
            log.error("查询设备历史失败: equipmentId={}", equipmentId, e);
            return "查询设备历史失败: " + e.getMessage();
        }
    }

    @Tool(description = "检索与当前故障相似的历史案例，基于故障描述进行语义匹配")
    public String searchSimilarCases(
            @ToolParam(description = "故障描述") String faultDescription,
            @ToolParam(description = "设备类型，可选", required = false) String equipmentType) {
        try {
            Map<String, Object> request = new java.util.HashMap<>();
            request.put("query", faultDescription);
            if (equipmentType != null) request.put("equipmentType", equipmentType);
            var result = knowledgeServiceClient.ragSearch(request);
            if (result != null && result.isSuccess() && result.getData() != null) {
                return objectMapper.writeValueAsString(result.getData());
            }
            return "未找到相似案例";
        } catch (Exception e) {
            log.error("检索相似案例失败", e);
            return "检索相似案例失败: " + e.getMessage();
        }
    }

    @Tool(description = "匹配FMEA故障模式库，根据故障现象找到已知的故障模式和解决方案")
    public String matchFaultMode(
            @ToolParam(description = "故障现象描述") String symptom) {
        try {
            Map<String, Object> request = Map.of("description", symptom, "limit", 5);
            var result = knowledgeServiceClient.matchFaultModes(request);
            if (result != null && result.isSuccess() && result.getData() != null) {
                return objectMapper.writeValueAsString(result.getData());
            }
            return "未匹配到故障模式";
        } catch (Exception e) {
            log.error("匹配故障模式失败", e);
            return "匹配故障模式失败: " + e.getMessage();
        }
    }

    @Tool(description = "从知识库中检索维修指导和标准操作规程SOP")
    public String searchKnowledge(
            @ToolParam(description = "搜索查询关键词") String query) {
        try {
            Map<String, Object> request = Map.of("query", query);
            var result = knowledgeServiceClient.ragSearch(request);
            if (result != null && result.isSuccess() && result.getData() != null) {
                return objectMapper.writeValueAsString(result.getData());
            }
            return "未找到相关知识";
        } catch (Exception e) {
            log.error("知识库检索失败", e);
            return "知识库检索失败: " + e.getMessage();
        }
    }

    @Tool(description = "查询设备的部件结构和关联故障模式知识图谱")
    public String queryEquipmentKnowledgeGraph(
            @ToolParam(description = "设备ID") String equipmentId) {
        try {
            var result = knowledgeServiceClient.getEquipmentKnowledgeGraph(equipmentId);
            if (result != null && result.isSuccess() && result.getData() != null) {
                return objectMapper.writeValueAsString(result.getData());
            }
            return "未找到设备知识图谱";
        } catch (Exception e) {
            log.error("查询设备知识图谱失败: equipmentId={}", equipmentId, e);
            return "查询设备知识图谱失败: " + e.getMessage();
        }
    }
}
