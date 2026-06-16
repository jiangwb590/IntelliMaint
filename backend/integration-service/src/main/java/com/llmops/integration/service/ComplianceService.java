package com.llmops.integration.service;

import com.llmops.integration.dto.ComplianceDTO;
import com.llmops.integration.entity.ComplianceAssessmentEntity;
import com.llmops.integration.entity.ComplianceAuditEntity;
import com.llmops.integration.entity.ComplianceClauseEntity;
import com.llmops.integration.repository.ComplianceAssessmentRepository;
import com.llmops.integration.repository.ComplianceAuditRepository;
import com.llmops.integration.repository.ComplianceClauseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 合规审计服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ComplianceService {

    private final ComplianceClauseRepository clauseRepository;
    private final ComplianceAuditRepository auditRepository;
    private final ComplianceAssessmentRepository assessmentRepository;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // ==================== 条款管理 ====================

    public List<ComplianceDTO.ClauseItem> getClauses(UUID workspaceId, String category) {
        List<ComplianceClauseEntity> clauses = category != null
                ? clauseRepository.findByWorkspaceIdAndCategoryOrderBySortOrderAsc(workspaceId, category)
                : clauseRepository.findByWorkspaceIdOrderBySortOrderAsc(workspaceId);
        return clauses.stream().map(this::toClauseItem).collect(Collectors.toList());
    }

    // ==================== 审计管理 ====================

    @Transactional
    public ComplianceDTO.AuditDetail createAudit(UUID workspaceId, UUID userId, String userName,
                                                  ComplianceDTO.CreateAuditRequest request) {
        ComplianceAuditEntity audit = ComplianceAuditEntity.builder()
                .workspaceId(workspaceId)
                .auditName(request.getAuditName())
                .status("PLANNED")
                .auditDate(request.getAuditDate() != null ? LocalDate.parse(request.getAuditDate()).atStartOfDay() : null)
                .auditorId(userId)
                .auditorName(request.getAuditorName() != null ? request.getAuditorName() : userName)
                .totalClauses(0)
                .compliantClauses(0)
                .nonCompliantClauses(0)
                .partialClauses(0)
                .notAssessedClauses(0)
                .build();
        audit = auditRepository.save(audit);
        return toAuditDetail(audit, Collections.emptyList());
    }

    @Transactional
    public ComplianceDTO.AuditDetail startAudit(UUID workspaceId, UUID auditId) {
        ComplianceAuditEntity audit = findAuditOrFail(auditId);
        if (!audit.getWorkspaceId().equals(workspaceId)) {
            throw new IllegalArgumentException("Audit does not belong to this workspace");
        }
        if (!"PLANNED".equals(audit.getStatus())) {
            throw new IllegalArgumentException("Only PLANNED audits can be started");
        }

        // Create assessments for all clauses in workspace
        List<ComplianceClauseEntity> clauses = clauseRepository.findByWorkspaceIdOrderBySortOrderAsc(workspaceId);
        for (ComplianceClauseEntity clause : clauses) {
            ComplianceAssessmentEntity assessment = ComplianceAssessmentEntity.builder()
                    .workspaceId(workspaceId)
                    .auditId(auditId)
                    .clauseId(clause.getId())
                    .result("NOT_ASSESSED")
                    .score(0)
                    .build();
            assessmentRepository.save(assessment);
        }

        audit.setStatus("IN_PROGRESS");
        audit.setTotalClauses(clauses.size());
        audit.setNotAssessedClauses(clauses.size());
        audit = auditRepository.save(audit);

        List<ComplianceAssessmentEntity> assessments = assessmentRepository.findByAuditIdOrderByClauseId(auditId);
        return toAuditDetail(audit, assessments);
    }

    public List<ComplianceDTO.AuditSummary> getAudits(UUID workspaceId, String status) {
        List<ComplianceAuditEntity> audits = status != null
                ? auditRepository.findByWorkspaceIdAndStatusOrderByCreatedAtDesc(workspaceId, status)
                : auditRepository.findByWorkspaceIdOrderByCreatedAtDesc(workspaceId);
        return audits.stream().map(this::toAuditSummary).collect(Collectors.toList());
    }

    public ComplianceDTO.AuditDetail getAuditDetail(UUID workspaceId, UUID auditId) {
        ComplianceAuditEntity audit = findAuditOrFail(auditId);
        if (!audit.getWorkspaceId().equals(workspaceId)) {
            throw new IllegalArgumentException("Audit does not belong to this workspace");
        }
        List<ComplianceAssessmentEntity> assessments = assessmentRepository.findByAuditIdOrderByClauseId(auditId);
        return toAuditDetail(audit, assessments);
    }

    @Transactional
    public ComplianceDTO.AssessmentItem assessClause(UUID workspaceId, UUID auditId, UUID userId, String userName,
                                                      ComplianceDTO.AssessClauseRequest request) {
        ComplianceAuditEntity audit = findAuditOrFail(auditId);
        if (!audit.getWorkspaceId().equals(workspaceId)) {
            throw new IllegalArgumentException("Audit does not belong to this workspace");
        }
        if (!"IN_PROGRESS".equals(audit.getStatus())) {
            throw new IllegalArgumentException("Audit is not in progress");
        }

        // Find the assessment for this clause
        List<ComplianceAssessmentEntity> assessments = assessmentRepository.findByAuditIdOrderByClauseId(auditId);
        ComplianceAssessmentEntity assessment = assessments.stream()
                .filter(a -> a.getClauseId().equals(request.getClauseId()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Assessment not found for clause: " + request.getClauseId()));

        assessment.setResult(request.getResult());
        assessment.setScore(request.getScore());
        assessment.setEvidence(request.getEvidence());
        assessment.setGap(request.getGap());
        assessment.setImprovementAction(request.getImprovementAction());
        assessment.setAssessedBy(userId);
        assessment.setAssessedByName(userName);
        assessment.setAssessedAt(LocalDateTime.now());
        assessment = assessmentRepository.save(assessment);

        // Update audit counters
        refreshAuditCounters(audit);
        assessmentRepository.flush();

        Map<UUID, ComplianceClauseEntity> clauseMap = batchLoadClauses(List.of(assessment));
        return toAssessmentItem(assessment, clauseMap);
    }

    @Transactional
    public ComplianceDTO.AuditDetail completeAudit(UUID workspaceId, UUID auditId) {
        ComplianceAuditEntity audit = findAuditOrFail(auditId);
        if (!audit.getWorkspaceId().equals(workspaceId)) {
            throw new IllegalArgumentException("Audit does not belong to this workspace");
        }
        if (!"IN_PROGRESS".equals(audit.getStatus())) {
            throw new IllegalArgumentException("Only IN_PROGRESS audits can be completed");
        }

        // Check all assessments are done
        long notAssessed = assessmentRepository.countByAuditIdAndResult(auditId, "NOT_ASSESSED");
        if (notAssessed > 0) {
            throw new IllegalArgumentException("There are " + notAssessed + " clauses not yet assessed");
        }

        // Calculate overall score
        List<ComplianceAssessmentEntity> assessments = assessmentRepository.findByAuditIdOrderByClauseId(auditId);
        int totalScore = assessments.stream().mapToInt(a -> a.getScore() != null ? a.getScore() : 0).sum();
        int maxScore = 0;
        for (ComplianceAssessmentEntity a : assessments) {
            ComplianceClauseEntity clause = clauseRepository.findById(a.getClauseId()).orElse(null);
            if (clause != null) maxScore += clause.getMaxScore();
        }
        audit.setOverallScore(maxScore > 0 ? (totalScore * 100 / maxScore) : 0);
        audit.setStatus("COMPLETED");
        refreshAuditCounters(audit);

        List<ComplianceAssessmentEntity> updatedAssessments = assessmentRepository.findByAuditIdOrderByClauseId(auditId);
        return toAuditDetail(audit, updatedAssessments);
    }

    // ==================== Private Helpers ====================

    private ComplianceAuditEntity findAuditOrFail(UUID auditId) {
        return auditRepository.findById(auditId)
                .orElseThrow(() -> new IllegalArgumentException("Audit not found: " + auditId));
    }

    private void refreshAuditCounters(ComplianceAuditEntity audit) {
        List<ComplianceAssessmentEntity> assessments = assessmentRepository.findByAuditIdOrderByClauseId(audit.getId());
        int compliant = 0, nonCompliant = 0, partial = 0, notAssessed = 0;
        int totalScore = 0, maxScore = 0;
        for (ComplianceAssessmentEntity a : assessments) {
            switch (a.getResult()) {
                case "COMPLIANT" -> compliant++;
                case "NON_COMPLIANT" -> nonCompliant++;
                case "PARTIAL" -> partial++;
                case "NOT_ASSESSED" -> notAssessed++;
            }
            totalScore += a.getScore() != null ? a.getScore() : 0;
            ComplianceClauseEntity clause = clauseRepository.findById(a.getClauseId()).orElse(null);
            if (clause != null) maxScore += clause.getMaxScore();
        }
        audit.setCompliantClauses(compliant);
        audit.setNonCompliantClauses(nonCompliant);
        audit.setPartialClauses(partial);
        audit.setNotAssessedClauses(notAssessed);
        audit.setTotalClauses(assessments.size());
        if (maxScore > 0) audit.setOverallScore(totalScore * 100 / maxScore);
        auditRepository.save(audit);
    }

    private ComplianceDTO.ClauseItem toClauseItem(ComplianceClauseEntity e) {
        return ComplianceDTO.ClauseItem.builder()
                .id(e.getId())
                .clauseNumber(e.getClauseNumber())
                .title(e.getTitle())
                .description(e.getDescription())
                .category(e.getCategory())
                .isRequired(e.getIsRequired())
                .maxScore(e.getMaxScore())
                .sortOrder(e.getSortOrder())
                .build();
    }

    private ComplianceDTO.AuditSummary toAuditSummary(ComplianceAuditEntity e) {
        return ComplianceDTO.AuditSummary.builder()
                .id(e.getId())
                .auditName(e.getAuditName())
                .status(e.getStatus())
                .auditDate(e.getAuditDate() != null ? e.getAuditDate().format(FMT) : null)
                .auditorName(e.getAuditorName())
                .overallScore(e.getOverallScore())
                .totalClauses(e.getTotalClauses())
                .compliantClauses(e.getCompliantClauses())
                .nonCompliantClauses(e.getNonCompliantClauses())
                .partialClauses(e.getPartialClauses())
                .notAssessedClauses(e.getNotAssessedClauses())
                .createdAt(e.getCreatedAt() != null ? e.getCreatedAt().format(FMT) : null)
                .build();
    }

    private ComplianceDTO.AuditDetail toAuditDetail(ComplianceAuditEntity e, List<ComplianceAssessmentEntity> assessments) {
        // Batch load clause info to avoid N+1
        Map<UUID, ComplianceClauseEntity> clauseMap = batchLoadClauses(assessments);
        return ComplianceDTO.AuditDetail.builder()
                .id(e.getId())
                .auditName(e.getAuditName())
                .status(e.getStatus())
                .auditDate(e.getAuditDate() != null ? e.getAuditDate().format(FMT) : null)
                .auditorName(e.getAuditorName())
                .overallScore(e.getOverallScore())
                .totalClauses(e.getTotalClauses())
                .compliantClauses(e.getCompliantClauses())
                .nonCompliantClauses(e.getNonCompliantClauses())
                .partialClauses(e.getPartialClauses())
                .notAssessedClauses(e.getNotAssessedClauses())
                .summary(e.getSummary())
                .assessments(assessments.stream().map(a -> toAssessmentItem(a, clauseMap)).collect(Collectors.toList()))
                .createdAt(e.getCreatedAt() != null ? e.getCreatedAt().format(FMT) : null)
                .build();
    }

    private Map<UUID, ComplianceClauseEntity> batchLoadClauses(List<ComplianceAssessmentEntity> assessments) {
        Set<UUID> clauseIds = assessments.stream()
                .map(ComplianceAssessmentEntity::getClauseId).collect(Collectors.toSet());
        if (clauseIds.isEmpty()) return Collections.emptyMap();
        return clauseRepository.findAllById(clauseIds).stream()
                .collect(Collectors.toMap(ComplianceClauseEntity::getId, c -> c));
    }

    private ComplianceDTO.AssessmentItem toAssessmentItem(ComplianceAssessmentEntity e, Map<UUID, ComplianceClauseEntity> clauseMap) {
        ComplianceClauseEntity clause = clauseMap.get(e.getClauseId());
        return ComplianceDTO.AssessmentItem.builder()
                .id(e.getId())
                .clauseId(e.getClauseId())
                .clauseNumber(clause != null ? clause.getClauseNumber() : "")
                .clauseTitle(clause != null ? clause.getTitle() : "")
                .category(clause != null ? clause.getCategory() : "")
                .result(e.getResult())
                .score(e.getScore())
                .maxScore(clause != null ? clause.getMaxScore() : 0)
                .evidence(e.getEvidence())
                .gap(e.getGap())
                .improvementAction(e.getImprovementAction())
                .assessedByName(e.getAssessedByName())
                .assessedAt(e.getAssessedAt() != null ? e.getAssessedAt().format(FMT) : null)
                .build();
    }
}
