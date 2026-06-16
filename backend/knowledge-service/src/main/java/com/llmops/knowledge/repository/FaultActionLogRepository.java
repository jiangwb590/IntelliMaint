package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.FaultActionLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface FaultActionLogRepository extends JpaRepository<FaultActionLog, UUID> {
    List<FaultActionLog> findByWorkspaceIdAndFaultCaseIdOrderByOccurredAtDesc(UUID workspaceId, UUID faultCaseId);
}
