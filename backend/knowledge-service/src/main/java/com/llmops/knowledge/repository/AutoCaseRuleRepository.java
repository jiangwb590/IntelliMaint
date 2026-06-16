package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.AutoCaseRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AutoCaseRuleRepository extends JpaRepository<AutoCaseRule, UUID> {
    List<AutoCaseRule> findByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);
    List<AutoCaseRule> findByWorkspaceIdAndEnabledOrderByCreatedAtDesc(UUID workspaceId, Boolean enabled);
}
