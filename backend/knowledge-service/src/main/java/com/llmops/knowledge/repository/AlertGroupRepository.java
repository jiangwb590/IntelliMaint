package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.AlertGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AlertGroupRepository extends JpaRepository<AlertGroup, UUID> {

    Optional<AlertGroup> findByGroupKey(String groupKey);

    List<AlertGroup> findByWorkspaceIdAndResolvedFalseOrderByCreatedAtDesc(UUID workspaceId);

    List<AlertGroup> findByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);

    List<AlertGroup> findByEquipmentIdAndResolvedFalseOrderByCreatedAtDesc(UUID equipmentId);
}
