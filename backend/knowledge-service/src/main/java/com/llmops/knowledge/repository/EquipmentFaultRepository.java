package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.EquipmentFault;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface EquipmentFaultRepository extends JpaRepository<EquipmentFault, UUID> {

    List<EquipmentFault> findByEquipmentId(UUID equipmentId);

    List<EquipmentFault> findByEquipmentIdAndStatus(UUID equipmentId, String status);
}
