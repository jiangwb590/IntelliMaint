package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.DiagnosisThresholdConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DiagnosisThresholdConfigRepository extends JpaRepository<DiagnosisThresholdConfig, UUID> {

    Optional<DiagnosisThresholdConfig> findByWorkspaceIdAndFaultType(UUID workspaceId, String faultType);

    List<DiagnosisThresholdConfig> findByWorkspaceId(UUID workspaceId);
}
