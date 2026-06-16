package com.llmops.knowledge.service;

import com.llmops.knowledge.dto.MaintenanceRecordDTO;
import com.llmops.knowledge.entity.MaintenanceRecord;
import com.llmops.knowledge.repository.EquipmentRepository;
import com.llmops.knowledge.repository.MaintenanceRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MaintenanceRecordService {

    private final MaintenanceRecordRepository recordRepository;
    private final EquipmentRepository equipmentRepository;

    public List<MaintenanceRecordDTO> listByEquipment(UUID equipmentId, UUID workspaceId) {
        validateEquipmentInWorkspace(equipmentId, workspaceId);
        return recordRepository.findByEquipmentIdOrderByMaintenanceDateDesc(equipmentId)
            .stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
    }

    @Transactional
    public MaintenanceRecordDTO create(MaintenanceRecordDTO dto, UUID workspaceId) {
        validateEquipmentInWorkspace(dto.getEquipmentId(), workspaceId);
        MaintenanceRecord record = new MaintenanceRecord();
        record.setEquipmentId(dto.getEquipmentId());
        record.setTitle(dto.getTitle());
        record.setMaintenanceType(dto.getMaintenanceType());
        record.setMaintenanceDate(dto.getMaintenanceDate());
        record.setDescription(dto.getDescription());
        record.setTechnician(dto.getTechnician());
        record.setCost(dto.getCost());
        record.setPartsUsed(dto.getPartsUsed());
        return toDTO(recordRepository.save(record));
    }

    private void validateEquipmentInWorkspace(UUID equipmentId, UUID workspaceId) {
        boolean exists = equipmentRepository.findByIdAndWorkspaceId(equipmentId, workspaceId).isPresent();
        if (!exists) {
            throw new IllegalArgumentException("equipment does not belong to workspace");
        }
    }

    private MaintenanceRecordDTO toDTO(MaintenanceRecord record) {
        MaintenanceRecordDTO dto = new MaintenanceRecordDTO();
        dto.setId(record.getId());
        dto.setEquipmentId(record.getEquipmentId());
        dto.setTitle(record.getTitle());
        dto.setMaintenanceType(record.getMaintenanceType());
        dto.setMaintenanceDate(record.getMaintenanceDate());
        dto.setDescription(record.getDescription());
        dto.setTechnician(record.getTechnician());
        dto.setCost(record.getCost());
        dto.setPartsUsed(record.getPartsUsed());
        dto.setStatus(record.getStatus());
        return dto;
    }
}
