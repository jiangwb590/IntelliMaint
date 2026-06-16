package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.Equipment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EquipmentRepository extends JpaRepository<Equipment, UUID> {

    List<Equipment> findByWorkspaceId(UUID workspaceId);

    List<Equipment> findByWorkspaceIdAndStatus(UUID workspaceId, String status);

    List<Equipment> findByStatus(String status);

    Optional<Equipment> findByIdAndWorkspaceId(UUID id, UUID workspaceId);
    
    Optional<Equipment> findByEquipmentCodeAndWorkspaceId(String equipmentCode, UUID workspaceId);
}
