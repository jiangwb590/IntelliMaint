package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.DiagnosisRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface DiagnosisRequestRepository extends JpaRepository<DiagnosisRequest, UUID> {
    List<DiagnosisRequest> findByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);
    List<DiagnosisRequest> findByEquipmentId(UUID equipmentId);
    java.util.Optional<DiagnosisRequest> findByIdAndWorkspaceId(UUID id, UUID workspaceId);
}
