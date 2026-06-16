package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.FaultTask;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface FaultTaskRepository extends JpaRepository<FaultTask, UUID> {
    List<FaultTask> findByWorkspaceIdAndFaultCaseIdOrderByCreatedAtDesc(UUID workspaceId, UUID faultCaseId);

    List<FaultTask> findByStatusNotAndDueAtIsNotNull(String status);

    List<FaultTask> findByStatusNotAndDueAtBetween(String status, LocalDateTime start, LocalDateTime end);

    List<FaultTask> findByStatusNotAndDueAtBefore(String status, LocalDateTime before);
}
