package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.AlertRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AlertRuleRepository extends JpaRepository<AlertRule, UUID> {

    /**
     * 查询工作空间下的规则
     */
    List<AlertRule> findByWorkspaceId(UUID workspaceId);

    /**
     * 查询启用的规则
     */
    List<AlertRule> findByWorkspaceIdAndEnabledTrue(UUID workspaceId);

    /**
     * 查询设备相关的规则（包括全局规则）
     */
    @Query("SELECT r FROM AlertRule r WHERE r.workspaceId = :workspaceId " +
            "AND r.enabled = true AND (r.equipmentId IS NULL OR r.equipmentId = :equipmentId)")
    List<AlertRule> findApplicableRules(@Param("workspaceId") UUID workspaceId,
                                         @Param("equipmentId") UUID equipmentId);

    /**
     * 查询指定类型的规则
     */
    List<AlertRule> findByWorkspaceIdAndRuleType(UUID workspaceId, String ruleType);
}
