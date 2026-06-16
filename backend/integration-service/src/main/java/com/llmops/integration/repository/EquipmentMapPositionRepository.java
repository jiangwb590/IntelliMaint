package com.llmops.integration.repository;

import com.llmops.integration.entity.EquipmentMapPositionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EquipmentMapPositionRepository extends JpaRepository<EquipmentMapPositionEntity, UUID> {

    List<EquipmentMapPositionEntity> findByFloorId(UUID floorId);

    List<EquipmentMapPositionEntity> findByWorkspaceId(UUID workspaceId);

    Optional<EquipmentMapPositionEntity> findByEquipmentIdAndFloorId(UUID equipmentId, UUID floorId);

    List<EquipmentMapPositionEntity> findByEquipmentId(UUID equipmentId);

    void deleteByFloorId(UUID floorId);

    long countByFloorId(UUID floorId);
}
