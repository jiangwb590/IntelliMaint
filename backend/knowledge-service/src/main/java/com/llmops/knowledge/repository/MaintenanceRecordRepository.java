package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.MaintenanceRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface MaintenanceRecordRepository extends JpaRepository<MaintenanceRecord, UUID> {

    List<MaintenanceRecord> findByEquipmentIdOrderByMaintenanceDateDesc(UUID equipmentId);

    List<MaintenanceRecord> findByWorkspaceIdAndEquipmentId(UUID workspaceId, UUID equipmentId);
}
