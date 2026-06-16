package com.llmops.knowledge.service;

import com.llmops.knowledge.dto.*;
import com.llmops.knowledge.entity.*;
import com.llmops.knowledge.repository.*;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class FaultCaseService {

    private static final String STATUS_PENDING = "PENDING_DIAGNOSIS";
    private static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    private static final String STATUS_TO_VERIFY = "TO_VERIFY";
    private static final String STATUS_CLOSED = "CLOSED";

    private static final String FAULT_TYPE_TEMPERATURE = "temperature";
    private static final String FAULT_TYPE_VIBRATION = "vibration";
    private static final String FAULT_TYPE_ELECTRICAL = "electrical";

    private static final Pattern STEP_SPLIT_PATTERN = Pattern.compile("[；;。.!?！？\\n]+");
    private static final int SOP_STEP_LIMIT = 10;

    private final FaultCaseRepository faultCaseRepository;
    private final FaultTaskRepository faultTaskRepository;
    private final FaultActionLogRepository faultActionLogRepository;
    private final EquipmentRepository equipmentRepository;
    private final EquipmentFaultRepository equipmentFaultRepository;
    private final DiagnosisRequestRepository diagnosisRequestRepository;
    private final FaultKnowledgeIndexService faultKnowledgeIndexService;
    private final FaultKnowledgeChunkRepository faultKnowledgeChunkRepository;
    private final DashScopeLLMService dashScopeLLMService;
    private final TaskNotificationService taskNotificationService;
    private final AutoCaseRuleRepository autoCaseRuleRepository;
    private final RuleOptimizationService ruleOptimizationService;
    private final FaultWorkflowService faultWorkflowService;
    private final SopProgressService sopProgressService;
    private final KnowledgeConflictDetector knowledgeConflictDetector;
    private final TransactionTemplate transactionTemplate;
    private final JdbcTemplate jdbcTemplate;
    private final EntityManager entityManager;
    private final PredictionResultRepository predictionResultRepository;

    @Transactional
    public FaultCaseDTO create(UUID workspaceId, String operatorId, FaultCaseCreateRequestDTO request) {
        validateCreateRequest(request);
        validateEquipmentInWorkspace(request.getEquipmentId(), workspaceId);

        FaultCase faultCase = new FaultCase();
        faultCase.setWorkspaceId(workspaceId);
        faultCase.setEquipmentId(request.getEquipmentId());
        faultCase.setDiagnosisRequestId(request.getDiagnosisRequestId());
        faultCase.setTitle(resolveTitle(request));
        faultCase.setDescription(resolveDescription(request));
        faultCase.setRiskLevel(request.getRiskLevel() == null ? "MEDIUM" : request.getRiskLevel());
        faultCase.setStatus(STATUS_PENDING);
        faultCase.setSopProgress(0);

        // 先保存实体并立即刷入数据库，避免后续长时间 LLM 调用导致 Hibernate session 状态不一致
        FaultCase saved = faultCaseRepository.saveAndFlush(faultCase);

        addLog(workspaceId, saved.getId(), "CREATE_CASE", null, saved.getStatus(), operatorId,
                "fault case created", "fault_case", saved.getId());

        // 填充 SOP 和引用（可能包含长时间 LLM / RAG 调用）
        fillSopAndCitations(workspaceId, saved, request.getFaultId());
        saved = faultCaseRepository.saveAndFlush(saved);

        // 重要：将实体从持久化上下文中分离，避免后续工作流操作时 JPA 同步导致覆盖诊断结果
        entityManager.detach(saved);

        return toDTO(saved, true);
    }

    /**
     * 内部创建方法（无独立事务，供其他服务在同一个事务内调用）
     */
    public FaultCaseDTO createInternal(UUID workspaceId, String operatorId, FaultCaseCreateRequestDTO request) {
        validateCreateRequest(request);
        validateEquipmentInWorkspace(request.getEquipmentId(), workspaceId);

        FaultCase faultCase = new FaultCase();
        faultCase.setWorkspaceId(workspaceId);
        faultCase.setEquipmentId(request.getEquipmentId());
        faultCase.setDiagnosisRequestId(request.getDiagnosisRequestId());
        faultCase.setTitle(resolveTitle(request));
        faultCase.setDescription(resolveDescription(request));
        faultCase.setRiskLevel(request.getRiskLevel() == null ? "MEDIUM" : request.getRiskLevel());
        faultCase.setStatus(STATUS_PENDING);
        faultCase.setSopProgress(0);

        FaultCase saved = faultCaseRepository.saveAndFlush(faultCase);

        addLog(workspaceId, saved.getId(), "CREATE_CASE", null, saved.getStatus(), operatorId,
                "fault case created", "fault_case", saved.getId());

        fillSopAndCitations(workspaceId, saved, request.getFaultId());
        saved = faultCaseRepository.saveAndFlush(saved);

        entityManager.detach(saved);
        return toDTO(saved, true);
    }

    public FaultCaseDTO triggerFromEvent(UUID workspaceId, String operatorId, FaultCaseEventTriggerRequestDTO event) {
        if (event == null || event.getEquipmentId() == null) {
            throw new IllegalArgumentException("equipmentId is required");
        }

        String severity = event.getSeverity() == null ? "MEDIUM" : event.getSeverity().toUpperCase(Locale.ROOT);
        String alarmMessage = event.getAlarmMessage() == null ? "" : event.getAlarmMessage();
        String alarmCode = event.getAlarmCode() == null ? "" : event.getAlarmCode();
        String alarmType = event.getAlarmCode() == null ? "" : event.getAlarmCode();

        log.info("Trigger event: equipmentId={}, severity={}, alarmCode={}, alarmMessage={}",
                event.getEquipmentId(), severity, alarmCode, alarmMessage);

        List<AutoCaseRule> enabledRules = autoCaseRuleRepository.findByWorkspaceIdAndEnabledOrderByCreatedAtDesc(workspaceId, true);
        log.info("Found {} enabled rules", enabledRules.size());

        AutoCaseRule matchedRule = null;

        for (AutoCaseRule rule : enabledRules) {
            boolean severityMatch = rule.getSeverity() == null || rule.getSeverity().equalsIgnoreCase(severity);
            boolean alarmTypeMatch = rule.getAlarmType() == null || alarmType.contains(rule.getAlarmType());
            boolean keywordMatch = true;
            if (rule.getKeywords() != null && !rule.getKeywords().isBlank()) {
                String keywordsStr = rule.getKeywords().trim();
                String[] keywords = keywordsStr.startsWith("[") ?
                        keywordsStr.replaceAll("[\\[\\]\"]", "").split(",") :
                        keywordsStr.split(",");
                keywordMatch = Arrays.stream(keywords).anyMatch(kw ->
                        alarmMessage.contains(kw.trim()) || alarmCode.contains(kw.trim()));
            }
            log.info("Rule {}: severity={}, alarmType={}, keyword={}",
                    rule.getRuleName(), severityMatch, alarmTypeMatch, keywordMatch);
            if (severityMatch && alarmTypeMatch && keywordMatch) {
                matchedRule = rule;
                break;
            }
        }

        if (matchedRule == null) {
            log.warn("No matching rule found for event");
            throw new IllegalArgumentException("event does not match any enabled rules");
        }

        FaultCaseCreateRequestDTO request = new FaultCaseCreateRequestDTO();
        request.setEquipmentId(event.getEquipmentId());
        request.setRiskLevel(matchedRule.getPriority() == null ? "MEDIUM" : matchedRule.getPriority());
        request.setTitle(String.format("自动建案[%s]", alarmCode.isBlank() ? alarmType : alarmCode));
        request.setDescription(String.format("规则:%s; 来源:%s; 告警码:%s; 告警信息:%s",
                matchedRule.getRuleName(),
                event.getSourceSystem() == null ? "unknown" : event.getSourceSystem(),
                alarmCode,
                alarmMessage));

        FaultCaseDTO dto = create(workspaceId, operatorId == null ? "system" : operatorId, request);
 faultCaseRepository.flush();
        addLog(workspaceId, dto.getId(), "AUTO_CREATE_CASE", null, dto.getStatus(), operatorId == null ? "system" : operatorId,
                "auto-created from event", "alarm_event", null);

        ruleOptimizationService.recordRuleTrigger(matchedRule.getId(), true);

        // 建案成功后异步触发工作流，失败不影响建案主流程
        final UUID finalCaseId = dto.getId();
        final String finalSeverity = severity;
        final String finalAlarmType = alarmType.isBlank() ? alarmCode : alarmType;
        try {
            faultWorkflowService.triggerWorkflow(workspaceId, finalCaseId, finalAlarmType, finalSeverity);
        } catch (Exception e) {
            log.warn("triggerWorkflow failed for caseId={}, ignored: {}", finalCaseId, e.getMessage());
        }

        // 重要：先清除 JPA 持久化上下文，避免后续操作触发实体同步导致覆盖诊断结果
        entityManager.clear();

        // 直接返回 DTO，不再重新查询实体（避免 JPA 管理实体导致数据覆盖）
        return dto;
    }

    public List<FaultCaseDTO> list(UUID workspaceId,
                                   String status,
                                   UUID equipmentId,
                                   String equipmentName,
                                   String equipmentCode,
                                   LocalDateTime startAt,
                                   LocalDateTime endAt) {
        return faultCaseRepository.findByWorkspaceIdOrderByUpdatedAtDesc(workspaceId)
                .stream()
                .filter(entity -> status == null || status.isBlank() || status.equals(entity.getStatus()))
                .filter(entity -> matchEquipment(entity, equipmentId, equipmentName, equipmentCode))
                .filter(entity -> startAt == null || (entity.getCreatedAt() != null && !entity.getCreatedAt().isBefore(startAt)))
                .filter(entity -> endAt == null || (entity.getCreatedAt() != null && !entity.getCreatedAt().isAfter(endAt)))
                .map(entity -> toDTO(entity, false))
                .collect(Collectors.toList());
    }

    public FaultCaseDTO get(UUID workspaceId, UUID id) {
        FaultCase entity = faultCaseRepository.findByIdAndWorkspaceId(id, workspaceId)
                .orElseThrow(() -> new IllegalArgumentException("fault case not found or no permission"));
        return toDTO(entity, true);
    }

    public void updateDiagnosisResult(UUID faultCaseId, Map<String, Object> body) {
        log.info("[FaultCaseService] updateDiagnosisResult called: faultCaseId={}, body={}", faultCaseId, body);
        
        Object conf = body.get("diagnosisConfidence");
        Object explanation = body.get("diagnosisExplanation");
        Object callChain = body.get("agentCallChain");

        BigDecimal confidenceValue = conf != null ? new BigDecimal(String.valueOf(conf)) : null;
        String explanationValue = explanation != null ? String.valueOf(explanation) : null;
        String callChainValue = callChain != null ? String.valueOf(callChain) : null;

        log.info("[FaultCaseService] Parsed values: confidence={}, explanation={}, callChain={}", 
                confidenceValue, 
                explanationValue != null ? explanationValue.substring(0, Math.min(100, explanationValue.length())) + "..." : null, 
                callChainValue != null ? callChainValue.substring(0, Math.min(100, callChainValue.length())) + "..." : null);

        if (confidenceValue == null && explanationValue == null && callChainValue == null) {
            log.warn("[FaultCaseService] No diagnosis data to update for faultCaseId={}", faultCaseId);
            return;
        }

        try {
            // 使用 JdbcTemplate 直接执行 SQL，UUID 转换为字符串避免类型问题
            String sql = "UPDATE fault_case SET " +
                    "diagnosis_confidence = COALESCE(CAST(? AS NUMERIC), diagnosis_confidence), " +
                    "diagnosis_explanation = COALESCE(?, diagnosis_explanation), " +
                    "agent_call_chain = COALESCE(?, agent_call_chain), " +
                    "updated_at = NOW() " +
                    "WHERE id = CAST(? AS UUID)";

            int rowsAffected = jdbcTemplate.update(sql, 
                    confidenceValue != null ? confidenceValue.toString() : null,
                    explanationValue, 
                    callChainValue, 
                    faultCaseId.toString());
            log.info("[FaultCaseService] JdbcTemplate update completed for faultCaseId={}, rowsAffected={}", faultCaseId, rowsAffected);
            
            // 验证更新是否成功
            String verifySql = "SELECT diagnosis_confidence FROM fault_case WHERE id = CAST(? AS UUID)";
            BigDecimal result = jdbcTemplate.queryForObject(verifySql, BigDecimal.class, faultCaseId.toString());
            log.info("[FaultCaseService] Verification query result for faultCaseId={}, diagnosis_confidence={}", faultCaseId, result);
        } catch (Exception e) {
            log.error("[FaultCaseService] Failed to update diagnosis result for faultCaseId={}: {}", faultCaseId, e.getMessage(), e);
        }
    }

    public FaultCase getRawEntity(UUID workspaceId, UUID id) {
        return faultCaseRepository.findByIdAndWorkspaceId(id, workspaceId)
                .orElseThrow(() -> new IllegalArgumentException("fault case not found or no permission"));
    }

    @Transactional
    public FaultCaseDTO transition(UUID workspaceId, UUID id, String operatorId, FaultCaseTransitionRequestDTO request) {
        FaultCase entity = faultCaseRepository.findByIdAndWorkspaceId(id, workspaceId)
                .orElseThrow(() -> new IllegalArgumentException("fault case not found or no permission"));

        String toStatus = request.getToStatus();
        validateTransition(entity.getStatus(), toStatus, entity.getSopProgress());

        String fromStatus = entity.getStatus();
        entity.setStatus(toStatus);
        FaultCase saved = faultCaseRepository.save(entity);

        addLog(workspaceId, id, "TRANSITION", fromStatus, toStatus, operatorId,
                request.getRemark(), "fault_case", id);

        // 当案例闭环时，更新预测准确率
        if (STATUS_CLOSED.equals(toStatus)) {
            updatePredictionAccuracy(entity);
        }

        return toDTO(saved, true);
    }

    /**
     * 更新预测准确率 - 在故障案例闭环时调用
     * 查找该设备最近的预测记录，根据实际故障发生情况更新准确率
     */
    private void updatePredictionAccuracy(FaultCase faultCase) {
        try {
            UUID equipmentId = faultCase.getEquipmentId();
            if (equipmentId == null) {
                return;
            }

            // 查找该设备最近7天内的预测记录
            LocalDateTime since = LocalDateTime.now().minusDays(7);
            List<PredictionResult> predictions = predictionResultRepository
                    .findByEquipmentIdAndCreatedAtAfterOrderByCreatedAtDesc(equipmentId, since);

            if (predictions.isEmpty()) {
                log.info("No recent predictions found for equipment: {}", equipmentId);
                return;
            }

            // 取最新的预测记录进行更新
            PredictionResult latestPrediction = predictions.get(0);
            
            // 标记实际故障已发生（因为创建了故障案例）
            latestPrediction.setActualFaultOccurred(true);
            latestPrediction.setActualFaultType(determineFaultType(faultCase));
            latestPrediction.setVerifiedAt(LocalDateTime.now());
            
            // 判断预测是否准确：预测风险级别为 high/critical 且实际发生了故障
            String riskLevel = latestPrediction.getRiskLevel();
            boolean predictedHighRisk = "high".equalsIgnoreCase(riskLevel) || "critical".equalsIgnoreCase(riskLevel);
            latestPrediction.setPredictionAccurate(predictedHighRisk);

            predictionResultRepository.save(latestPrediction);
            log.info("Updated prediction accuracy: predictionId={}, accurate={}, riskLevel={}, faultType={}",
                    latestPrediction.getId(), predictedHighRisk, riskLevel, latestPrediction.getActualFaultType());

        } catch (Exception e) {
            log.error("Failed to update prediction accuracy for fault case: {}", faultCase.getId(), e);
        }
    }

    /**
     * 根据故障案例内容判断故障类型
     */
    private String determineFaultType(FaultCase faultCase) {
        String title = faultCase.getTitle() == null ? "" : faultCase.getTitle().toLowerCase();
        String description = faultCase.getDescription() == null ? "" : faultCase.getDescription().toLowerCase();
        String combined = title + " " + description;

        if (combined.contains("温度") || combined.contains("温升") || combined.contains("过热")) {
            return "temperature";
        }
        if (combined.contains("振动") || combined.contains("震动")) {
            return "vibration";
        }
        if (combined.contains("电气") || combined.contains("电流") || combined.contains("电压") || combined.contains("短路")) {
            return "electrical";
        }
        if (combined.contains("液压") || combined.contains("压力") || combined.contains("泄漏")) {
            return "hydraulic";
        }
        if (combined.contains("润滑") || combined.contains("油液")) {
            return "lubrication";
        }
        return "other";
    }

    @Transactional
    public FaultTaskDTO createTask(UUID workspaceId, UUID id, String operatorId, FaultTaskCreateRequestDTO request) {
        FaultCase entity = faultCaseRepository.findByIdAndWorkspaceId(id, workspaceId)
                .orElseThrow(() -> new IllegalArgumentException("fault case not found or no permission"));

        FaultTask task = new FaultTask();
        task.setWorkspaceId(workspaceId);
        task.setFaultCaseId(entity.getId());
        task.setTitle(request.getTitle() == null ? "故障处置任务" : request.getTitle());
        task.setAssignee(request.getAssignee());
        task.setDueAt(request.getDueAt());
        task.setPriority(request.getPriority() == null ? "MEDIUM" : request.getPriority());
        task.setStatus("TODO");

        FaultTask saved = faultTaskRepository.save(task);

        taskNotificationService.createTaskNotification(
                workspaceId,
                saved.getId(),
                entity.getId(),
                saved.getAssignee(),
                "新的处置任务",
                String.format("案例[%s]分配给你，优先级:%s", entity.getTitle(), saved.getPriority()),
                "INFO"
        );

        addLog(workspaceId, id, "CREATE_TASK", entity.getStatus(), entity.getStatus(), operatorId,
                "task created", "fault_task", saved.getId());

        return toTaskDTO(saved);
    }

    @Transactional
    public FaultCaseDTO updateSopProgress(UUID workspaceId, UUID id, String operatorId, FaultCaseSopProgressRequestDTO request) {
        FaultCase entity = faultCaseRepository.findByIdAndWorkspaceId(id, workspaceId)
                .orElseThrow(() -> new IllegalArgumentException("fault case not found or no permission"));

        Integer progress = request.getSopProgress() == null ? calculateProgressFromSteps(request.getSopSteps()) : request.getSopProgress();
        entity.setSopProgress(Math.max(0, Math.min(100, progress)));
        if (request.getSopSteps() != null) {
            entity.setSopSteps(request.getSopSteps());
        }

        FaultCase saved = faultCaseRepository.save(entity);

        addLog(workspaceId, id, "UPDATE_SOP_PROGRESS", saved.getStatus(), saved.getStatus(), operatorId,
                request.getRemark(), "fault_case", id);

        return toDTO(saved, true);
    }

    @Transactional
    public FaultCaseDTO completeSopStep(UUID workspaceId, UUID id, int stepIndex, String operatorId, String remark) {
        FaultCase entity = faultCaseRepository.findByIdAndWorkspaceId(id, workspaceId)
                .orElseThrow(() -> new IllegalArgumentException("fault case not found or no permission"));

        List<Map<String, Object>> steps = entity.getSopSteps();
        if (steps == null || steps.isEmpty()) {
            throw new IllegalArgumentException("该故障案例没有SOP步骤");
        }
        if (stepIndex < 0 || stepIndex >= steps.size()) {
            throw new IllegalArgumentException("步骤索引超出范围: " + stepIndex);
        }

        Map<String, Object> step = steps.get(stepIndex);
        step.put("done", true);
        step.put("completedAt", LocalDateTime.now().toString());
        if (operatorId != null) {
            step.put("completedBy", operatorId);
        }

        // 重新计算进度
        int progress = calculateProgressFromSteps(steps);
        entity.setSopProgress(progress);
        entity.setSopSteps(steps);

        FaultCase saved = faultCaseRepository.save(entity);

        String stepDesc = (String) step.getOrDefault("text",
                step.getOrDefault("action", step.getOrDefault("description", "步骤" + (stepIndex + 1))));
        addLog(workspaceId, id, "COMPLETE_SOP_STEP", saved.getStatus(), saved.getStatus(), operatorId,
                "完成SOP步骤" + (stepIndex + 1) + ": " + stepDesc + (remark != null ? " - " + remark : ""),
                "fault_case", id);

        return toDTO(saved, true);
    }

    public List<FaultActionLogDTO> listLogs(UUID workspaceId, UUID id) {
        return faultActionLogRepository.findByWorkspaceIdAndFaultCaseIdOrderByOccurredAtDesc(workspaceId, id)
                .stream()
                .map(this::toLogDTO)
                .collect(Collectors.toList());
    }

    public FaultCaseRoiMetricsDTO roiMetrics(UUID workspaceId, LocalDateTime startAt, LocalDateTime endAt) {
        List<FaultCase> cases = faultCaseRepository.findByWorkspaceIdOrderByUpdatedAtDesc(workspaceId)
                .stream()
                .filter(entity -> startAt == null || (entity.getCreatedAt() != null && !entity.getCreatedAt().isBefore(startAt)))
                .filter(entity -> endAt == null || (entity.getCreatedAt() != null && !entity.getCreatedAt().isAfter(endAt)))
                .collect(Collectors.toList());

        long totalCases = cases.size();
        long closedCases = cases.stream().filter(entity -> STATUS_CLOSED.equals(entity.getStatus())).count();

        double avgMttrHours = cases.stream()
                .filter(entity -> STATUS_CLOSED.equals(entity.getStatus()))
                .filter(entity -> entity.getCreatedAt() != null && entity.getUpdatedAt() != null)
                .mapToLong(entity -> java.time.Duration.between(entity.getCreatedAt(), entity.getUpdatedAt()).toMinutes())
                .average()
                .orElse(0d) / 60.0;

        double sopAdoptionRate = cases.stream()
                .filter(entity -> entity.getSopProgress() != null)
                .mapToInt(entity -> entity.getSopProgress())
                .average()
                .orElse(0d);

        long overdueTaskCount = faultTaskRepository.findByStatusNotAndDueAtBefore("DONE", LocalDateTime.now())
                .stream()
                .filter(task -> workspaceId.equals(task.getWorkspaceId()))
                .count();

        Map<String, Long> grouped = cases.stream()
                .collect(Collectors.groupingBy(entity -> entity.getEquipmentId() + "::" + safeLower(entity.getTitle()), Collectors.counting()));
        long repeatedGroups = grouped.values().stream().filter(count -> count > 1).count();
        double repeatFaultRate = totalCases == 0 ? 0d : (repeatedGroups * 100.0 / totalCases);

        FaultCaseRoiMetricsDTO dto = new FaultCaseRoiMetricsDTO();
        dto.setTotalCases(totalCases);
        dto.setClosedCases(closedCases);
        dto.setAvgMttrHours(round2(avgMttrHours));
        dto.setRepeatFaultRate(round2(repeatFaultRate));
        dto.setOverdueTaskCount(overdueTaskCount);
        dto.setSopAdoptionRate(round2(sopAdoptionRate));
        return dto;
    }

    private void fillSopAndCitations(UUID workspaceId, FaultCase faultCase, UUID faultId) {
        log.info("fillSopAndCitations called: workspaceId={}, equipmentId={}, faultId={}",
                workspaceId, faultCase.getEquipmentId(), faultId);

        // 从 description 中提取关键词作为查询
        String query = extractKeywordsFromDescription(faultCase.getDescription(), faultCase.getTitle());
        log.info("RAG search query: {}", query);

        // 使用混合检索（文本 + 向量）
        List<FaultRagSearchResultDTO> ragResults = faultKnowledgeIndexService.search(
                workspaceId,
                null,  // 不限制 equipmentId
                query,
                5,
                "hybrid"  // 使用混合检索
        );
        log.info("RAG search returned {} results", ragResults.size());

        List<Map<String, Object>> steps = buildDynamicSopSteps(faultCase.getEquipmentId(), faultId, ragResults, faultCase);
        faultCase.setSopSteps(steps);

        List<Map<String, Object>> citations = ragResults.stream().map(item -> {
            Map<String, Object> map = new HashMap<>();
            map.put("sourceType", item.getSourceType());
            map.put("sourceId", item.getSourceId());
            map.put("equipmentId", item.getEquipmentId());
            map.put("title", item.getTitle());
            map.put("score", item.getScore());
            map.put("content", item.getContent());
            return map;
        }).collect(Collectors.toList());
        faultCase.setCitations(citations);

        List<String> partSuggestions = extractPartSuggestions(ragResults);
        faultCase.setRecommendedParts(partSuggestions);
    }

    private String extractKeywordsFromDescription(String description, String title) {
        if (description == null || description.isBlank()) {
            return title == null ? "" : title;
        }

        // 从 description 中提取 "告警信息:" 后面的内容
        String alarmMessage = "";
        if (description.contains("告警信息:")) {
            String[] parts = description.split("告警信息:");
            if (parts.length > 1) {
                alarmMessage = parts[1].trim();
            }
        }

        // 提取核心关键词，去掉状态词
        String keywords = alarmMessage
                .replaceAll("(偏移|异常|超标|故障|报警|告警)", "")
                .trim();

        // 进一步简化：只保留前2-3个字的核心词
        if (keywords.length() > 4) {
            // 例如："液压系统压力" -> "液压"
            keywords = keywords.substring(0, Math.min(4, keywords.length()));
        }

        if (keywords.isBlank()) {
            keywords = alarmMessage;
        }

        if (keywords.isBlank()) {
            keywords = title == null ? description : title;
        }

        return keywords;
    }

    private List<Map<String, Object>> buildDynamicSopSteps(UUID equipmentId,
                                                           UUID faultId,
                                                           List<FaultRagSearchResultDTO> ragResults,
                                                           FaultCase faultCase) {
        String faultType = resolveFaultType(faultId);
        Equipment equipment = equipmentRepository.findById(equipmentId).orElse(null);
        String model = equipment == null ? null : equipment.getModel();
        String equipmentCode = equipment == null ? null : equipment.getEquipmentCode();

        List<Map<String, Object>> structuredSteps = buildStructuredSopSteps(ragResults, faultCase);

        // 如果结构化步骤非空，直接使用
        if (!structuredSteps.isEmpty()) {
            return structuredSteps;
        }

        // fallback：使用模板步骤
        List<String> baseSteps = selectSopTemplateSteps(faultType, model, equipmentCode);
        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 0; i < baseSteps.size(); i++) {
            result.add(step(i + 1, baseSteps.get(i), false, "TEMPLATE"));
        }
        return result;
    }

    private List<Map<String, Object>> buildStructuredSopSteps(List<FaultRagSearchResultDTO> ragResults,
                                                               FaultCase faultCase) {
        if (ragResults == null || ragResults.isEmpty()) {
            return Collections.emptyList();
        }

        StringBuilder combinedContent = new StringBuilder();
        for (FaultRagSearchResultDTO item : ragResults) {
            if (item != null && item.getContent() != null) {
                combinedContent.append(item.getContent()).append("\n\n");
            }
        }

        if (combinedContent.length() == 0) {
            return Collections.emptyList();
        }

        String faultDescription = faultCase.getTitle();
        if (faultCase.getDescription() != null && !faultCase.getDescription().isEmpty()) {
            faultDescription = faultCase.getTitle() + " - " + faultCase.getDescription();
        }

        List<SopStep> sopSteps = dashScopeLLMService.extractStructuredSopSteps(
                combinedContent.toString(), faultDescription, SOP_STEP_LIMIT);

        if (sopSteps.isEmpty()) {
            return Collections.emptyList();
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (SopStep s : sopSteps) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("seq", s.getSeq() > 0 ? s.getSeq() : result.size() + 1);
            map.put("text", s.getAction());
            map.put("action", s.getAction());
            map.put("detail", s.getDetail());
            map.put("expectedResult", s.getExpectedResult());
            map.put("verificationMethod", s.getVerificationMethod());
            map.put("toolRequired", s.getToolRequired() != null ? s.getToolRequired() : Collections.emptyList());
            map.put("estimatedMinutes", s.getEstimatedMinutes() > 0 ? s.getEstimatedMinutes() : 5);
            map.put("mandatory", s.isMandatory());
            map.put("weight", s.isMandatory() ? 1.0 : 0.3);
            map.put("done", false);
            map.put("source", "RAG");
            map.put("doneAt", null);
            result.add(map);
        }
        log.info("buildStructuredSopSteps produced {} steps", result.size());
        return result;
    }

    private String resolveFaultType(UUID faultId) {
        if (faultId == null) {
            return null;
        }
        return equipmentFaultRepository.findById(faultId)
                .map(EquipmentFault::getFaultType)
                .map(type -> type == null ? null : type.toLowerCase(Locale.ROOT).trim())
                .orElse(null);
    }

    private List<String> selectSopTemplateSteps(String faultType, String model, String equipmentCode) {
        String modelKey = model == null ? "" : model.toLowerCase(Locale.ROOT);
        String codeKey = equipmentCode == null ? "" : equipmentCode.toLowerCase(Locale.ROOT);

        if (FAULT_TYPE_TEMPERATURE.equals(faultType) && modelKey.contains("cnc")) {
            return List.of(
                    "核对告警码、温升曲线与发生时间窗口",
                    "检查冷却系统（风扇/冷却液/散热器）状态",
                    "检查主轴与伺服回路温度传感与连接",
                    "执行降载试运行并记录温度恢复情况",
                    "按建议备件处置后复测并记录结论"
            );
        }

        if (FAULT_TYPE_TEMPERATURE.equals(faultType) && codeKey.startsWith("pump")) {
            return List.of(
                    "核对温度报警与工况时间窗口",
                    "检查泵体冷却与润滑状态",
                    "检查密封与空化风险",
                    "执行低负载复测并记录温升变化",
                    "完成处置并复测确认"
            );
        }

        if (FAULT_TYPE_TEMPERATURE.equals(faultType)) {
            return List.of(
                    "核对告警码、温升曲线与发生时间窗口",
                    "检查冷却系统（风扇/冷却液/散热器）状态",
                    "检查温度传感器与接线可靠性",
                    "降额试运行并记录温度恢复情况",
                    "按建议备件处置并复测"
            );
        }

        if (FAULT_TYPE_VIBRATION.equals(faultType) && modelKey.contains("robot")) {
            return List.of(
                    "采集振动频谱并与历史基线对比",
                    "检查机器人关节减速机间隙与润滑",
                    "检查紧固件与末端执行器连接",
                    "执行低速空载与额定负载复测",
                    "记录结论并确认复发风险"
            );
        }

        if (FAULT_TYPE_VIBRATION.equals(faultType)) {
            return List.of(
                    "采集振动频谱并与历史基线对比",
                    "检查轴承、联轴器、紧固件状态",
                    "执行对中/动平衡检查与修正",
                    "低速空载与额定负载复测",
                    "记录复测结果并确认风险等级"
            );
        }

        if (FAULT_TYPE_ELECTRICAL.equals(faultType)) {
            return List.of(
                    "核对保护动作/报警码/电流电压曲线",
                    "检查接线端子、接触器、继电器状态",
                    "执行绝缘与接地检查",
                    "分段送电验证并监测关键参数",
                    "记录处置结果并复核风险"
            );
        }

        if (modelKey.contains("cnc")) {
            return List.of(
                    "确认故障现象与告警信息",
                    "检查主轴、伺服及联动回路状态",
                    "执行推荐处置并记录结果"
            );
        }

        if (modelKey.contains("pump") || codeKey.startsWith("pump")) {
            return List.of(
                    "确认故障现象与工况参数",
                    "检查泵体、密封与进出口状态",
                    "执行推荐处置并记录结果"
            );
        }

        return List.of(
                "确认故障现象与告警信息",
                "检查关键部件状态与连接",
                "执行推荐处置并记录结果"
        );
    }

    private List<String> mergeSopSteps(List<String> baseSteps, List<String> ragSteps) {
        LinkedHashSet<String> merged = new LinkedHashSet<>();

        for (String stepText : baseSteps) {
            String normalized = normalizeStepText(stepText);
            if (!normalized.isBlank()) {
                merged.add(stepText.trim());
            }
        }

        for (String stepText : ragSteps) {
            if (merged.size() >= SOP_STEP_LIMIT) {
                break;
            }
            String normalized = normalizeStepText(stepText);
            if (normalized.isBlank()) {
                continue;
            }
            boolean duplicated = merged.stream()
                    .map(this::normalizeStepText)
                    .anyMatch(existing -> existing.equals(normalized));
            if (!duplicated) {
                merged.add(stepText.trim());
            }
        }

        if (merged.isEmpty()) {
            return List.of(
                    "确认故障现象与告警信息",
                    "检查关键部件状态与连接",
                    "执行推荐处置并记录结果"
            );
        }

        return new ArrayList<>(merged).stream().limit(SOP_STEP_LIMIT).collect(Collectors.toList());
    }

    private String normalizeStepText(String stepText) {
        if (stepText == null) {
            return "";
        }
        return stepText.replaceAll("\\s+", "").trim().toLowerCase(Locale.ROOT);
    }

    private List<String> extractPartSuggestions(List<FaultRagSearchResultDTO> ragResults) {
        Set<String> parts = new LinkedHashSet<>();
        for (FaultRagSearchResultDTO item : ragResults) {
            if (item.getMetadata() != null && item.getMetadata().get("recommendedPart") instanceof String part) {
                if (!part.isBlank()) {
                    parts.add(part);
                }
            }
        }
        if (parts.isEmpty()) {
            parts.add("请根据设备手册与现场库存确认备件");
        }
        return new ArrayList<>(parts);
    }

    private int calculateProgressFromSteps(List<Map<String, Object>> steps) {
        return sopProgressService.calculateProgress(steps);
    }

    private void validateTransition(String from, String to, Integer sopProgress) {
        if (to == null || to.isBlank()) {
            throw new IllegalArgumentException("toStatus is required");
        }

        boolean legal = switch (from) {
            case STATUS_PENDING -> STATUS_IN_PROGRESS.equals(to);
            case STATUS_IN_PROGRESS -> STATUS_TO_VERIFY.equals(to);
            case STATUS_TO_VERIFY -> STATUS_CLOSED.equals(to) || STATUS_IN_PROGRESS.equals(to);
            default -> false;
        };

        if (!legal) {
            throw new IllegalArgumentException("illegal status transition: " + from + " -> " + to);
        }

        // 只有当有 SOP 步骤时才验证进度
        int progress = sopProgress == null ? 0 : sopProgress;
        // 进度为 0 时表示可能没有 SOP 步骤，允许跳过验证
        if (progress > 0) {
            if (STATUS_TO_VERIFY.equals(to) && progress < 60) {
                throw new IllegalArgumentException("SOP进度需达到60%才能提交验证，当前进度：" + progress + "%");
            }
            if (STATUS_CLOSED.equals(to) && progress < 80) {
                throw new IllegalArgumentException("SOP进度需达到80%才能闭环，当前进度：" + progress + "%");
            }
        }
    }

    private void validateCreateRequest(FaultCaseCreateRequestDTO request) {
        if (request == null) {
            throw new IllegalArgumentException("request is required");
        }
        if (request.getEquipmentId() == null) {
            throw new IllegalArgumentException("equipmentId is required");
        }
    }

    private void validateEquipmentInWorkspace(UUID equipmentId, UUID workspaceId) {
        boolean exists = equipmentRepository.findByIdAndWorkspaceId(equipmentId, workspaceId).isPresent();
        if (!exists) {
            throw new IllegalArgumentException("equipment does not belong to workspace");
        }
    }

    private boolean matchEquipment(FaultCase entity, UUID equipmentId, String equipmentName, String equipmentCode) {
        if (equipmentId != null && !equipmentId.equals(entity.getEquipmentId())) {
            return false;
        }

        if ((equipmentName == null || equipmentName.isBlank()) && (equipmentCode == null || equipmentCode.isBlank())) {
            return true;
        }

        Optional<Equipment> equipmentOpt = equipmentRepository.findById(entity.getEquipmentId());
        if (equipmentOpt.isEmpty()) {
            return false;
        }

        Equipment equipment = equipmentOpt.get();
        if (equipmentName != null && !equipmentName.isBlank()) {
            String name = equipment.getName() == null ? "" : equipment.getName();
            if (!name.toLowerCase(Locale.ROOT).contains(equipmentName.toLowerCase(Locale.ROOT))) {
                return false;
            }
        }

        if (equipmentCode != null && !equipmentCode.isBlank()) {
            String code = equipment.getEquipmentCode() == null ? "" : equipment.getEquipmentCode();
            if (!code.toLowerCase(Locale.ROOT).contains(equipmentCode.toLowerCase(Locale.ROOT))) {
                return false;
            }
        }

        return true;
    }

    private String resolveTitle(FaultCaseCreateRequestDTO request) {
        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            return request.getTitle();
        }
        if (request.getFaultId() != null) {
            Optional<EquipmentFault> fault = equipmentFaultRepository.findById(request.getFaultId());
            if (fault.isPresent() && fault.get().getTitle() != null && !fault.get().getTitle().isBlank()) {
                return fault.get().getTitle();
            }
        }
        if (request.getDiagnosisRequestId() != null) {
            Optional<DiagnosisRequest> diagnosis = diagnosisRequestRepository.findById(request.getDiagnosisRequestId());
            if (diagnosis.isPresent() && diagnosis.get().getTitle() != null && !diagnosis.get().getTitle().isBlank()) {
                return diagnosis.get().getTitle();
            }
        }
        return "未命名故障案例";
    }

    private String resolveDescription(FaultCaseCreateRequestDTO request) {
        if (request.getDescription() != null && !request.getDescription().isBlank()) {
            return request.getDescription();
        }
        if (request.getFaultId() != null) {
            Optional<EquipmentFault> fault = equipmentFaultRepository.findById(request.getFaultId());
            if (fault.isPresent()) {
                return fault.get().getDescription();
            }
        }
        if (request.getDiagnosisRequestId() != null) {
            Optional<DiagnosisRequest> diagnosis = diagnosisRequestRepository.findById(request.getDiagnosisRequestId());
            if (diagnosis.isPresent()) {
                return diagnosis.get().getDescription();
            }
        }
        return null;
    }

    private String safeLower(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private Map<String, Object> step(int seq, String text, boolean done, String source) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("seq", seq);
        map.put("text", text);
        map.put("done", done);
        map.put("source", source);
        return map;
    }

    private void addLog(UUID workspaceId,
                        UUID faultCaseId,
                        String action,
                        String fromStatus,
                        String toStatus,
                        String operatorId,
                        String remark,
                        String sourceType,
                        UUID sourceId) {
        FaultActionLog log = new FaultActionLog();
        log.setWorkspaceId(workspaceId);
        log.setFaultCaseId(faultCaseId);
        log.setAction(action);
        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);
        log.setOperatorId(operatorId);
        log.setRemark(remark);
        log.setSourceType(sourceType);
        log.setSourceId(sourceId);
        log.setOccurredAt(LocalDateTime.now());
        faultActionLogRepository.save(log);
    }

    private FaultCaseDTO toDTO(FaultCase entity, boolean includeTasks) {
        FaultCaseDTO dto = new FaultCaseDTO();
        dto.setId(entity.getId());
        dto.setWorkspaceId(entity.getWorkspaceId());
        dto.setEquipmentId(entity.getEquipmentId());
        dto.setDiagnosisRequestId(entity.getDiagnosisRequestId());
        dto.setTitle(entity.getTitle());
        dto.setDescription(entity.getDescription());
        dto.setStatus(entity.getStatus());
        dto.setRiskLevel(entity.getRiskLevel());
        dto.setSopProgress(entity.getSopProgress());
        dto.setSopSteps(entity.getSopSteps());
        dto.setRecommendedParts(entity.getRecommendedParts());
        dto.setCitations(entity.getCitations());
        dto.setCreatedAt(entity.getCreatedAt());
        dto.setUpdatedAt(entity.getUpdatedAt());

        // 工作流 & 诊断相关
        dto.setWorkflowExecutionId(entity.getWorkflowExecutionId());
        dto.setDiagnosisConfidence(entity.getDiagnosisConfidence());
        dto.setDiagnosisExplanation(entity.getDiagnosisExplanation());
        dto.setAgentCallChain(entity.getAgentCallChain());
        dto.setDiagnosisRating(entity.getDiagnosisRating());

        if (includeTasks) {
            List<FaultTaskDTO> tasks = faultTaskRepository
                    .findByWorkspaceIdAndFaultCaseIdOrderByCreatedAtDesc(entity.getWorkspaceId(), entity.getId())
                    .stream()
                    .map(this::toTaskDTO)
                    .collect(Collectors.toList());
            dto.setTasks(tasks);
        }

        return dto;
    }

    private FaultTaskDTO toTaskDTO(FaultTask entity) {
        FaultTaskDTO dto = new FaultTaskDTO();
        dto.setId(entity.getId());
        dto.setFaultCaseId(entity.getFaultCaseId());
        dto.setTitle(entity.getTitle());
        dto.setAssignee(entity.getAssignee());
        dto.setDueAt(entity.getDueAt());
        dto.setPriority(entity.getPriority());
        dto.setStatus(entity.getStatus());
        dto.setCreatedAt(entity.getCreatedAt());
        return dto;
    }

    private FaultActionLogDTO toLogDTO(FaultActionLog entity) {
        FaultActionLogDTO dto = new FaultActionLogDTO();
        dto.setId(entity.getId());
        dto.setFaultCaseId(entity.getFaultCaseId());
        dto.setAction(entity.getAction());
        dto.setFromStatus(entity.getFromStatus());
        dto.setToStatus(entity.getToStatus());
        dto.setOperatorId(entity.getOperatorId());
        dto.setRemark(entity.getRemark());
        dto.setSourceType(entity.getSourceType());
        dto.setSourceId(entity.getSourceId());
        dto.setOccurredAt(entity.getOccurredAt());

        // B4-4: 语义化映射
        Map<String, String[]> actionMap = Map.of(
            "AUTO_CREATE_CASE",    new String[]{"系统自动建案", "robot"},
            "CREATE_CASE",         new String[]{"手动创建案例", "plus"},
            "STATUS_CHANGE",       new String[]{"状态变更", "swap"},
            "CREATE_TASK",         new String[]{"创建处置任务", "check"},
            "UPDATE_SOP_PROGRESS", new String[]{"更新SOP进度", "tool"},
            "REVIEW_SUBMITTED",    new String[]{"提交案例复盘", "audit"},
            "KNOWLEDGE_CREATED",   new String[]{"知识已沉淀", "database"},
            "DIAGNOSIS_COMPLETE",  new String[]{"诊断完成", "check-circle"},
            "WORKFLOW_STARTED",    new String[]{"工作流已启动", "play-circle"}
        );
        String[] labelAndIcon = actionMap.getOrDefault(entity.getAction(), new String[]{entity.getAction(), "info"});
        dto.setDisplayText(labelAndIcon[0]);
        dto.setIcon(labelAndIcon[1]);

        return dto;
    }

    @Transactional
    public void rateDiagnosis(UUID workspaceId, UUID id, String operatorId, Integer rating, String comment) {
        FaultCase faultCase = faultCaseRepository.findByIdAndWorkspaceId(id, workspaceId)
                .orElseThrow(() -> new IllegalArgumentException("fault case not found or no permission"));
        faultCase.setDiagnosisRating(rating);
        faultCaseRepository.save(faultCase);
        String remark = String.format("诊断评分:%d%s", rating,
                comment != null && !comment.isBlank() ? ("；备注:" + comment) : "");
        addLog(workspaceId, id, "DIAGNOSIS_RATING", null, faultCase.getStatus(), operatorId, remark, "fault_case", id);
        log.info("Diagnosis rated: caseId={}, rating={}", id, rating);
    }

    /**
     * 更新故障案例关联的工单ID（一键派工时调用）
     * 同时将状态从 PENDING_DIAGNOSIS 变更为 IN_PROGRESS
     */
    @Transactional
    public void updateWorkOrderId(UUID workspaceId, UUID faultCaseId, UUID workOrderId, String operatorId) {
        FaultCase faultCase = faultCaseRepository.findByIdAndWorkspaceId(faultCaseId, workspaceId)
                .orElseThrow(() -> new IllegalArgumentException("fault case not found or no permission"));

        // 检查是否已派工
        if (faultCase.getWorkOrderId() != null) {
            throw new IllegalArgumentException("fault case already dispatched to work order: " + faultCase.getWorkOrderId());
        }

        String fromStatus = faultCase.getStatus();
        
        // 更新工单ID和状态
        faultCase.setWorkOrderId(workOrderId);
        faultCase.setStatus(STATUS_IN_PROGRESS);
        
        faultCaseRepository.save(faultCase);
        
        addLog(workspaceId, faultCaseId, "DISPATCH", fromStatus, STATUS_IN_PROGRESS, operatorId,
                "一键派工完成，工单ID: " + workOrderId, "work_order", workOrderId);
        
        log.info("Fault case dispatched: caseId={}, workOrderId={}, status={}", faultCaseId, workOrderId, STATUS_IN_PROGRESS);
    }

    /**
     * 工单完成时更新故障案例状态（从 IN_PROGRESS 到 TO_VERIFY）
     */
    @Transactional
    public void onWorkOrderCompleted(UUID workspaceId, UUID faultCaseId, String operatorId) {
        FaultCase faultCase = faultCaseRepository.findByIdAndWorkspaceId(faultCaseId, workspaceId)
                .orElseThrow(() -> new IllegalArgumentException("fault case not found or no permission"));

        String fromStatus = faultCase.getStatus();
        
        // 状态流转: IN_PROGRESS -> TO_VERIFY
        if (!STATUS_IN_PROGRESS.equals(fromStatus)) {
            log.warn("Fault case status is not IN_PROGRESS, cannot complete: caseId={}, status={}", faultCaseId, fromStatus);
            return;
        }
        
        faultCase.setStatus(STATUS_TO_VERIFY);
        faultCaseRepository.save(faultCase);
        
        addLog(workspaceId, faultCaseId, "WORK_ORDER_COMPLETED", fromStatus, STATUS_TO_VERIFY, operatorId,
                "工单完成，待验证", "fault_case", faultCaseId);
        
        log.info("Fault case status updated to TO_VERIFY: caseId={}", faultCaseId);
    }

    @Transactional
    public void submitReview(UUID workspaceId, UUID caseId, String operatorId, FaultCaseReviewDTO review) {
        FaultCase faultCase = faultCaseRepository.findById(caseId)
                .orElseThrow(() -> new RuntimeException("Case not found"));
        if (!faultCase.getWorkspaceId().equals(workspaceId)) {
            throw new RuntimeException("Access denied");
        }

        String reviewContent = String.format("根因:%s; 解决方案:%s; 预防措施:%s; 难度:%d; 分类:%s; 经验:%s",
                review.getRootCause(), review.getSolution(), review.getPreventiveMeasures(),
                review.getDifficulty(), review.getCategory(), review.getLessonsLearned());

        addLog(workspaceId, caseId, "REVIEW_SUBMITTED", null, faultCase.getStatus(), operatorId, reviewContent, "fault_case", caseId);

        // 自动沉淀知识到故障知识库
        depositKnowledgeFromReview(workspaceId, faultCase, review);

        addLog(workspaceId, caseId, "KNOWLEDGE_CREATED", null, faultCase.getStatus(), "system",
                String.format("知识已沉淀: 分类=%s, 难度=%d", review.getCategory(), review.getDifficulty()),
                "knowledge", caseId);
    }

    private void depositKnowledgeFromReview(UUID workspaceId, FaultCase faultCase, FaultCaseReviewDTO review) {
        // B4-1: 调用LLM生成结构化知识内容
        String knowledgeContent = dashScopeLLMService.extractStructuredKnowledge(
                faultCase.getTitle(),
                review.getRootCause(),
                review.getSolution(),
                review.getLessonsLearned()
        );

        // B4-1: 校验内容质量
        if (!validateKnowledgeEntry(knowledgeContent)) {
            log.warn("Knowledge content failed validation, skip deposit for case: {}", faultCase.getId());
            return;
        }

        // B4-2: 冲突检测
        String faultType = review.getCategory();
        List<String> conflicts = knowledgeConflictDetector.detectConflicts(workspaceId, faultType, knowledgeContent);

        // 构建 metadata - 包含结构化解决方案步骤
        Map<String, Object> metadata = new HashMap<>();
        
        // 存储解决方案作为 SOP 步骤
        if (review.getSolution() != null && !review.getSolution().isEmpty()) {
            List<Map<String, Object>> sopSteps = new ArrayList<>();
            String[] steps = review.getSolution().split("[;；\n]");
            for (int i = 0; i < steps.length; i++) {
                String step = steps[i].trim();
                if (step.length() >= 5) {
                    Map<String, Object> stepMap = new LinkedHashMap<>();
                    stepMap.put("text", step);
                    stepMap.put("done", false);
                    stepMap.put("source", "REVIEW");
                    sopSteps.add(stepMap);
                }
            }
            metadata.put("sopSteps", sopSteps);
            log.info("Stored {} SOP steps in metadata", sopSteps.size());
        }
        
        // 存储根因分析
        if (review.getRootCause() != null) {
            metadata.put("rootCause", review.getRootCause());
        }
        
        // 存储预防措施
        if (review.getPreventiveMeasures() != null) {
            metadata.put("preventiveMeasures", review.getPreventiveMeasures());
        }
        
        if (!conflicts.isEmpty()) {
            String conflictNote = "检测到潜在冲突：" + String.join("；", conflicts);
            metadata.put("conflictNote", conflictNote);
            metadata.put("verificationStatus", "pending_review");
            log.warn("Knowledge conflict detected for case {}: {}", faultCase.getId(), conflictNote);
        }

        // 保存到故障知识库
        FaultKnowledgeChunk knowledgeChunk = new FaultKnowledgeChunk();
        knowledgeChunk.setWorkspaceId(workspaceId);
        knowledgeChunk.setEquipmentId(faultCase.getEquipmentId());
        knowledgeChunk.setSourceType("case_review");
        knowledgeChunk.setSourceId(faultCase.getId());
        knowledgeChunk.setTitle(faultCase.getTitle() + " - 案例经验");
        knowledgeChunk.setContent(knowledgeContent);
        knowledgeChunk.setEnabled(true);
        knowledgeChunk.setMetadata(metadata);

        faultKnowledgeChunkRepository.save(knowledgeChunk);
        log.info("Deposited knowledge from case review: {}", faultCase.getId());

        // 创建向量索引
        try {
            faultKnowledgeIndexService.indexCaseReview(workspaceId, faultCase, knowledgeContent, metadata);
            log.info("Created vector index for case review: {}", faultCase.getId());
        } catch (Exception e) {
            log.error("Failed to create vector index for case review: {}", faultCase.getId(), e);
        }
    }

    private boolean validateKnowledgeEntry(String content) {
        if (content == null || content.isBlank()) {
            return false;
        }
        if (content.length() < 20) {
            return false;
        }
        List<String> keywords = List.of("检查", "更换", "调整", "清洁", "测试", "校准", "维护", "修复");
        return keywords.stream().anyMatch(content::contains);
    }
}
