package com.llmops.integration.repository;

import com.llmops.integration.entity.EquipmentOeeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * 设备OEE指标 Repository
 */
@Repository
public interface EquipmentOeeRepository extends JpaRepository<EquipmentOeeEntity, UUID> {

    List<EquipmentOeeEntity> findByEquipmentIdAndDateBetweenOrderByDateAsc(
            UUID equipmentId, LocalDate startDate, LocalDate endDate);

    List<EquipmentOeeEntity> findByEquipmentIdAndDate(UUID equipmentId, LocalDate date);

    List<EquipmentOeeEntity> findByWorkspaceIdAndDate(UUID workspaceId, LocalDate date);

    List<EquipmentOeeEntity> findByWorkspaceIdAndDateBetweenOrderByDateAsc(
            UUID workspaceId, LocalDate startDate, LocalDate endDate);

    List<EquipmentOeeEntity> findByWorkspaceIdAndDateIn(
            UUID workspaceId, List<LocalDate> dates);
}
