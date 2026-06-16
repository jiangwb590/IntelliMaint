package com.llmops.workflow.feign;

import com.llmops.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

/**
 * 知识库服务Feign客户端
 */
@FeignClient(name = "knowledge-service", url = "${knowledge-service.url:http://localhost:8084}")
public interface KnowledgeServiceClient {

    /**
     * 搜索知识库
     */
    @PostMapping("/knowledge-bases/{id}/search")
    List<Map<String, Object>> search(@PathVariable("id") String knowledgeBaseId,
                                      @RequestBody Map<String, Object> request);

    /**
     * 获取诊断阈值配置
     */
    @GetMapping("/diagnosis-thresholds/{faultType}")
    Map<String, Object> getDiagnosisThreshold(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @PathVariable("faultType") String faultType);

    /**
     * 回写诊断结果到故障案例
     */
    @PostMapping("/fault-cases/{faultCaseId}/diagnosis-result")
    Map<String, Object> updateDiagnosisResult(
            @PathVariable("faultCaseId") String faultCaseId,
            @RequestBody Map<String, Object> body);

    /**
     * 获取设备的历史故障记录
     */
    @GetMapping("/equipment/{equipmentId}/faults")
    Result<List<Map<String, Object>>> getEquipmentFaults(
            @PathVariable("equipmentId") String equipmentId);

    /**
     * RAG语义搜索：检索相似案例和知识
     */
    @PostMapping("/diagnosis/rag-search")
    Result<List<Map<String, Object>>> ragSearch(
            @RequestBody Map<String, Object> request);

    /**
     * 匹配FMEA故障模式库
     */
    @PostMapping("/fault-modes/match")
    Result<List<Map<String, Object>>> matchFaultModes(
            @RequestBody Map<String, Object> request);

    /**
     * 获取设备知识图谱（部件结构和关联故障模式）
     */
    @GetMapping("/fault-modes/equipment/{equipmentId}/knowledge-graph")
    Result<Map<String, Object>> getEquipmentKnowledgeGraph(
            @PathVariable("equipmentId") String equipmentId);
}
