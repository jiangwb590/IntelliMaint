package com.llmops.workflow.engine.node;

import com.llmops.workflow.dto.WorkflowNode;
import com.llmops.workflow.engine.ExecutionContext;
import com.llmops.workflow.engine.NodeExecutionResult;
import com.llmops.workflow.engine.NodeExecutor;
import com.llmops.workflow.feign.KnowledgeServiceClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 *置信度决策节点执行器
 * 根据诊断置信度决定工作流下一跳路径：auto / approval / re-diagnose
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ConfidenceDecisionNodeExecutor implements NodeExecutor {

 /** 默认自动处理阈值 */
 private static final double DEFAULT_AUTO_THRESHOLD =0.8;
 /** 默认人工审批阈值 */
 private static final double DEFAULT_HUMAN_THRESHOLD =0.5;

 private final KnowledgeServiceClient knowledgeServiceClient;

 @Override
 public String getNodeType() {
 return "confidence_decision";
 }

 @Override
 public NodeExecutionResult execute(WorkflowNode node, ExecutionContext context) {
 log.info("[ConfidenceDecisionNodeExecutor] 开始执行置信度决策节点: nodeId={}", node.getId());

 //读取置信度，默认0.5
 double confidence =0.5;
 Object confVal = context.getVariable("diagnosisConfidence");
 if (confVal != null) {
 try {
 confidence = Double.parseDouble(confVal.toString());
 } catch (NumberFormatException e) {
 log.warn("[ConfidenceDecisionNodeExecutor] diagnosisConfidence解析失败: {}, 使用默认值0.5", confVal);
 }
 }

 // 优先读取故障类型：faultType -> diagnosisFaultType -> DEFAULT
 String faultType = "DEFAULT";
 Object ftVal = context.getVariable("faultType");
 if (ftVal != null && !ftVal.toString().isBlank()) {
 faultType = ftVal.toString().trim();
 } else {
 Object dftVal = context.getVariable("diagnosisFaultType");
 if (dftVal != null && !dftVal.toString().isBlank()) {
 faultType = dftVal.toString().trim();
 }
 }

 // 阈值回退链路：knowledge-service配置 -> 节点data配置 -> 默认值
 double autoThreshold = DEFAULT_AUTO_THRESHOLD;
 double humanThreshold = DEFAULT_HUMAN_THRESHOLD;

 Object wsVal = context.getVariable("workspaceId");
 if (wsVal != null) {
 try {
 Map<String, Object> thresholdResp = knowledgeServiceClient.getDiagnosisThreshold(
 String.valueOf(wsVal), faultType
 );
 @SuppressWarnings("unchecked")
 Map<String, Object> data = thresholdResp != null && thresholdResp.get("data") instanceof Map
 ? (Map<String, Object>) thresholdResp.get("data")
 : null;
 if (data != null) {
 Object autoVal = data.get("autoExecuteThreshold");
 Object humanVal = data.get("humanApprovalThreshold");
 if (autoVal != null) {
 autoThreshold = Double.parseDouble(String.valueOf(autoVal));
 }
 if (humanVal != null) {
 humanThreshold = Double.parseDouble(String.valueOf(humanVal));
 }
 }
 } catch (Exception e) {
 log.warn("[ConfidenceDecisionNodeExecutor]读取诊断阈值配置失败，回退到节点配置/默认值: {}", e.getMessage());
 }
 }

 Map<String, Object> nodeData = node.getData();
 if (nodeData != null) {
 if (autoThreshold == DEFAULT_AUTO_THRESHOLD && nodeData.get("autoThreshold") != null) {
 try {
 autoThreshold = Double.parseDouble(String.valueOf(nodeData.get("autoThreshold")));
 } catch (Exception ignored) {
 }
 }
 if (humanThreshold == DEFAULT_HUMAN_THRESHOLD && nodeData.get("humanThreshold") != null) {
 try {
 humanThreshold = Double.parseDouble(String.valueOf(nodeData.get("humanThreshold")));
 } catch (Exception ignored) {
 }
 }
 }

 // 根据置信度决定路径
 String nextPath;
 if (confidence > autoThreshold) {
 nextPath = "auto";
 } else if (confidence >= humanThreshold) {
 nextPath = "approval";
 } else {
 nextPath = "rediagnose";
 }

 // 写入 context
 context.setVariable("nextPath", nextPath);
 context.setVariable("decisionFaultType", faultType);

 log.info("[ConfidenceDecisionNodeExecutor] 决策完成: confidence={}, faultType={}, autoThreshold={}, humanThreshold={}, nextPath={}",
 confidence, faultType, autoThreshold, humanThreshold, nextPath);

 return NodeExecutionResult.builder()
 .success(true)
 .outputs(Map.of(
 "nextPath", nextPath,
 "confidence", confidence,
 "decisionFaultType", faultType,
 "autoThreshold", autoThreshold,
 "humanThreshold", humanThreshold
 ))
 .build();
 }
}
