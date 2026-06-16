package com.llmops.workflow.engine.node;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.workflow.agent.fault.FaultDiagnosisService;
import com.llmops.workflow.agent.fault.dto.DiagnosisResult;
import com.llmops.workflow.agent.fault.dto.FaultDiagnosisContext;
import com.llmops.workflow.dto.WorkflowNode;
import com.llmops.workflow.engine.ExecutionContext;
import com.llmops.workflow.engine.NodeExecutionResult;
import com.llmops.workflow.engine.NodeExecutor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 故障诊断节点执行器
 * 调用多智能体编排器完成故障诊断，结果写入执行上下文
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FaultDiagnosisNodeExecutor implements NodeExecutor {

    private final FaultDiagnosisService faultDiagnosisService;
    private final ObjectMapper objectMapper;

    @Value("${knowledge-service.url:http://localhost:8084}")
    private String knowledgeServiceUrl;

    private final RestTemplate restTemplate = new RestTemplate();

    @Override
    public String getNodeType() {
        return "fault_diagnosis";
    }

    @Override
    public NodeExecutionResult execute(WorkflowNode node, ExecutionContext context) {
        log.info("[FaultDiagnosisNodeExecutor] 开始执行故障诊断节点: nodeId={}", node.getId());

        try {
            // 从 context 读取变量（容错处理 null）
            String faultCaseIdStr    = getStringVariable(context, "faultCaseId");
            String workspaceIdStr    = getStringVariable(context, "workspaceId");
            String equipmentIdStr    = getStringVariable(context, "equipmentId");
            String faultTitle        = getStringVariable(context, "faultTitle");
            String faultDescription  = getStringVariable(context, "faultDescription");
            String severity          = getStringVariable(context, "severity");
            String equipmentModel    = getStringVariable(context, "equipmentModel");

            // 构建 FaultDiagnosisContext
            FaultDiagnosisContext diagCtx = FaultDiagnosisContext.builder()
                    .faultCaseId(parseUUID(faultCaseIdStr))
                    .workspaceId(parseUUID(workspaceIdStr))
                    .equipmentId(parseUUID(equipmentIdStr))
                    .faultTitle(faultTitle)
                    .faultDescription(faultDescription)
                    .severity(severity != null ? severity : "MEDIUM")
                    .equipmentModel(equipmentModel)
                    .build();

            log.info("[FaultDiagnosisNodeExecutor] 调用 FaultDiagnosisService, faultCaseId={}", faultCaseIdStr);

            // 调用多智能体诊断服务
            DiagnosisResult result = faultDiagnosisService.diagnose(diagCtx).block();

            // 序列化 callChain
            String callChainJson = "[]";
            try {
                if (result.getCallChain() != null) {
                    callChainJson = objectMapper.writeValueAsString(result.getCallChain());
                }
            } catch (Exception e) {
                log.warn("[FaultDiagnosisNodeExecutor] callChain 序列化失败", e);
            }

            // 写入 context
            context.setVariable("diagnosisRootCause",      result.getRootCause());
            context.setVariable("diagnosisConfidence",     result.getConfidence());
            context.setVariable("diagnosisRecommendedPath", result.getRecommendedPath());
            context.setVariable("diagnosisExplanation",    result.getExplanation());
            context.setVariable("diagnosisCallChain",      callChainJson);

            // 构建 outputs
            Map<String, Object> outputs = new HashMap<>();
            outputs.put("diagnosisRootCause",       result.getRootCause());
            outputs.put("diagnosisConfidence",      result.getConfidence());
            outputs.put("diagnosisRecommendedPath", result.getRecommendedPath());
            outputs.put("diagnosisExplanation",     result.getExplanation());
            outputs.put("diagnosisCallChain",       callChainJson);

            log.info("[FaultDiagnosisNodeExecutor] 诊断完成: confidence={}, path={}",
                    result.getConfidence(), result.getRecommendedPath());

            // 回写诊断结果到 knowledge-service fault_case 表
            if (faultCaseIdStr != null) {
                try {
                    Map<String, Object> diagnosisResult = new HashMap<>();
                    diagnosisResult.put("diagnosisConfidence", result.getConfidence());
                    diagnosisResult.put("diagnosisExplanation", result.getExplanation());
                    diagnosisResult.put("agentCallChain", callChainJson);

                    HttpHeaders headers = new HttpHeaders();
                    headers.setContentType(MediaType.APPLICATION_JSON);
                    HttpEntity<Map<String, Object>> entity = new HttpEntity<>(diagnosisResult, headers);

                    String url = knowledgeServiceUrl + "/fault-cases/" + faultCaseIdStr + "/diagnosis-result";
                    restTemplate.postForEntity(url, entity, Map.class);
                    log.info("[FaultDiagnosisNodeExecutor] 诊断结果已回写到 fault_case: {}", faultCaseIdStr);
                } catch (Exception ex) {
                    log.warn("[FaultDiagnosisNodeExecutor] 回写诊断结果失败，忽略: {}", ex.getMessage(), ex);
                }
            }

            return NodeExecutionResult.builder()
                    .success(true)
                    .outputs(outputs)
                    .build();

        } catch (Exception e) {
            log.error("[FaultDiagnosisNodeExecutor] 故障诊断节点执行异常，启用降级", e);

            // 降级：写入保底值，不让工作流中断
            context.setVariable("diagnosisConfidence",      0.5);
            context.setVariable("diagnosisRecommendedPath", "approval");
            context.setVariable("diagnosisRootCause",       "诊断服务异常: " + e.getMessage());
            context.setVariable("diagnosisExplanation",     "FaultDiagnosisNodeExecutor 执行异常，已降级至人工审批路径");
            context.setVariable("diagnosisCallChain",       "[]");

            Map<String, Object> fallbackOutputs = new HashMap<>();
            fallbackOutputs.put("diagnosisConfidence",      0.5);
            fallbackOutputs.put("diagnosisRecommendedPath", "approval");
            fallbackOutputs.put("diagnosisRootCause",       "诊断服务异常: " + e.getMessage());
            fallbackOutputs.put("diagnosisExplanation",     "FaultDiagnosisNodeExecutor 执行异常，已降级至人工审批路径");
            fallbackOutputs.put("diagnosisCallChain",       "[]");

            return NodeExecutionResult.builder()
                    .success(true)
                    .outputs(fallbackOutputs)
                    .build();
        }
    }

    /**
     * 安全读取 String 变量，null 时返回 null
     */
    private String getStringVariable(ExecutionContext context, String name) {
        Object val = context.getVariable(name);
        if (val == null) return null;
        String s = val.toString().trim();
        return s.isEmpty() ? null : s;
    }

    /**
     * 安全解析 UUID，失败返回 null
     */
    private UUID parseUUID(String s) {
        if (s == null) return null;
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            log.warn("[FaultDiagnosisNodeExecutor] UUID 解析失败: {}", s);
            return null;
        }
    }
}
