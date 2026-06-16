package com.llmops.integration.repository;

import com.llmops.integration.entity.ReportScheduleEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ReportScheduleRepository extends JpaRepository<ReportScheduleEntity, UUID> {

    List<ReportScheduleEntity> findByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);

    List<ReportScheduleEntity> findByWorkspaceIdAndEnabledTrue(UUID workspaceId);

    List<ReportScheduleEntity> findByTemplateIdOrderByCreatedAtDesc(UUID templateId);
}
