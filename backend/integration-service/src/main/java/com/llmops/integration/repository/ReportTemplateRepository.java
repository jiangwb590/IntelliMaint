package com.llmops.integration.repository;

import com.llmops.integration.entity.ReportTemplateEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ReportTemplateRepository extends JpaRepository<ReportTemplateEntity, UUID> {

    List<ReportTemplateEntity> findByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);

    List<ReportTemplateEntity> findByWorkspaceIdAndCategoryOrderByCreatedAtDesc(UUID workspaceId, String category);

    Optional<ReportTemplateEntity> findByTemplateCode(String templateCode);

    List<ReportTemplateEntity> findByIsSystemTrue();
}
