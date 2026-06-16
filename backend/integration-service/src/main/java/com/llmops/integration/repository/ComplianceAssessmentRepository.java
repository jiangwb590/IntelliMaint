package com.llmops.integration.repository;

import com.llmops.integration.entity.ComplianceAssessmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ComplianceAssessmentRepository extends JpaRepository<ComplianceAssessmentEntity, UUID> {

    List<ComplianceAssessmentEntity> findByAuditIdOrderByClauseId(UUID auditId);

    List<ComplianceAssessmentEntity> findByAuditIdAndResult(UUID auditId, String result);

    long countByAuditIdAndResult(UUID auditId, String result);
}
