package com.llmops.workflow.agent.fault;

import com.alibaba.cloud.ai.graph.agent.flow.agent.SupervisorAgent;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.workflow.agent.fault.dto.AgentCallRecord;
import com.llmops.workflow.agent.fault.dto.DiagnosisResult;
import com.llmops.workflow.agent.fault.dto.EvidenceItem;
import com.llmops.workflow.agent.fault.dto.FaultDiagnosisContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class FaultDiagnosisService {

    private final SupervisorAgent diagnosisSupervisor;
    private final ObjectMapper objectMapper;

    public Mono<DiagnosisResult> diagnose(FaultDiagnosisContext context) {
        return Mono.fromCallable(() -> executeDiagnosis(context));
    }

    private DiagnosisResult executeDiagnosis(FaultDiagnosisContext context) {
        long startTime = System.currentTimeMillis();
        String diagnosisPrompt = buildDiagnosisPrompt(context);

        try {
            Optional<OverAllState> result = diagnosisSupervisor.invoke(diagnosisPrompt);

            if (result.isPresent()) {
                DiagnosisResult diagnosisResult = extractDiagnosisResult(result.get(), context);
                diagnosisResult = determineExecutionPath(diagnosisResult);
                log.info("Diagnosis completed in {}ms, confidence={}, path={}",
                        System.currentTimeMillis() - startTime,
                        diagnosisResult.getConfidence(),
                        diagnosisResult.getRecommendedPath());
                return diagnosisResult;
            }

            return buildFallbackResult(context);
        } catch (Exception e) {
            log.error("Diagnosis failed for fault case: {}", context.getFaultCaseId(), e);
            return buildErrorResult(context, e.getMessage());
        }
    }

    private String buildDiagnosisPrompt(FaultDiagnosisContext context) {
        return String.format("""
                请对以下设备故障进行诊断分析：
                
                【设备信息】
                - 设备ID: %s
                - 设备型号: %s
                
                【故障信息】
                - 故障标题: %s
                - 故障描述: %s
                - 严重程度: %s
                
                请协调专家Agent进行诊断，给出故障根因、置信度和建议措施。
                """,
                context.getEquipmentId(),
                context.getEquipmentModel() != null ? context.getEquipmentModel() : "未知",
                context.getFaultTitle(),
                context.getFaultDescription(),
                context.getSeverity() != null ? context.getSeverity() : "MEDIUM");
    }

    private DiagnosisResult extractDiagnosisResult(OverAllState state, FaultDiagnosisContext context) {
        List<AgentCallRecord> callRecords = new ArrayList<>();

        String[] agentKeys = {"equipment_expert_result", "case_analyst_result", "knowledge_expert_result"};
        double maxConfidence = 0.0;
        String bestRootCause = "无法确定故障根因";
        String bestAction = "建议人工检查";

        for (String key : agentKeys) {
            Optional<Object> agentResult = state.value(key);
            if (agentResult.isPresent()) {
                try {
                    String resultText = agentResult.get() instanceof AssistantMessage am ?
                            am.getText() : agentResult.get().toString();
                    JsonNode json = objectMapper.readTree(resultText);

                    double confidence = json.has("confidence") ? json.get("confidence").asDouble() : 0.5;
                    String rootCause = json.has("root_cause") ? json.get("root_cause").asText() : "";
                    String action = json.has("recommended_action") ? json.get("recommended_action").asText() : "";

                    AgentCallRecord record = AgentCallRecord.builder()
                            .agentName(key.replace("_result", ""))
                            .conclusion(rootCause)
                            .confidence(confidence)
                            .durationMs(0L)
                            .build();
                    callRecords.add(record);

                    if (confidence > maxConfidence) {
                        maxConfidence = confidence;
                        bestRootCause = rootCause;
                        bestAction = action;
                    }
                } catch (Exception e) {
                    log.warn("Failed to parse agent result for key {}: {}", key, e.getMessage());
                }
            }
        }

        return DiagnosisResult.builder()
                .rootCause(bestRootCause)
                .confidence(maxConfidence)
                .explanation(bestAction)
                .callChain(callRecords)
                .build();
    }

    private DiagnosisResult determineExecutionPath(DiagnosisResult result) {
        if (result.getConfidence() > 0.8) {
            result.setRecommendedPath("auto");
        } else if (result.getConfidence() >= 0.5) {
            result.setRecommendedPath("approval");
        } else {
            result.setRecommendedPath("re-diagnose");
        }
        return result;
    }

    private DiagnosisResult buildFallbackResult(FaultDiagnosisContext context) {
        return DiagnosisResult.builder()
                .rootCause("诊断未返回有效结果")
                .confidence(0.3)
                .recommendedPath("re-diagnose")
                .explanation("多智能体诊断未能达成有效共识，建议人工介入")
                .callChain(Collections.emptyList())
                .build();
    }

    private DiagnosisResult buildErrorResult(FaultDiagnosisContext context, String errorMsg) {
        return DiagnosisResult.builder()
                .rootCause("诊断过程发生错误")
                .confidence(0.0)
                .recommendedPath("re-diagnose")
                .explanation("诊断错误: " + errorMsg)
                .callChain(Collections.emptyList())
                .build();
    }
}
