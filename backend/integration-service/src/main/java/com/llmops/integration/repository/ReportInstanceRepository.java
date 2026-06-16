package com.llmops.integration.repository;

import com.llmops.integration.entity.ReportInstanceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ReportInstanceRepository extends JpaRepository<ReportInstanceEntity, UUID> {

    List<ReportInstanceEntity> findByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);

    List<ReportInstanceEntity> findByWorkspaceIdAndTemplateIdOrderByCreatedAtDesc(UUID workspaceId, UUID templateId);

    List<ReportInstanceEntity> findByWorkspaceIdAndStatusOrderByCreatedAtDesc(UUID workspaceId, String status);

    List<ReportInstanceEntity> findByGeneratedByOrderByCreatedAtDesc(UUID generatedBy);

    @Query("SELECT r FROM ReportInstanceEntity r WHERE r.workspaceId = :workspaceId AND r.status = 'COMPLETED' ORDER BY r.createdAt DESC")
    List<ReportInstanceEntity> findCompletedByWorkspaceId(UUID workspaceId);
}
