package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.EquipmentComponent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface EquipmentComponentRepository extends JpaRepository<EquipmentComponent, UUID> {

    List<EquipmentComponent> findByEquipmentId(UUID equipmentId);

    List<EquipmentComponent> findByWorkspaceIdAndCategory(UUID workspaceId, String category);
}
