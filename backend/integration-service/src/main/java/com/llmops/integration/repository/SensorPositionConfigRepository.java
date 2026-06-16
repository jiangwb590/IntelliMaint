package com.llmops.integration.repository;

import com.llmops.integration.entity.SensorPositionConfigEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * 传感器位置配置Repository
 */
@Repository
public interface SensorPositionConfigRepository extends JpaRepository<SensorPositionConfigEntity, UUID> {

    List<SensorPositionConfigEntity> findByEquipmentIdOrderBySortOrderAsc(UUID equipmentId);

    List<SensorPositionConfigEntity> findByEquipmentIdAndZoneNameOrderBySortOrderAsc(UUID equipmentId, String zoneName);

    void deleteByEquipmentId(UUID equipmentId);
}
