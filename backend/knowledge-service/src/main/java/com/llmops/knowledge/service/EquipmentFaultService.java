package com.llmops.knowledge.service;

import com.llmops.knowledge.dto.EquipmentFaultDTO;
import com.llmops.knowledge.entity.EquipmentFault;
import com.llmops.knowledge.repository.EquipmentFaultRepository;
import com.llmops.knowledge.repository.EquipmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class EquipmentFaultService {

    private final EquipmentFaultRepository faultRepository;
    private final EquipmentRepository equipmentRepository;
    private final FaultKnowledgeIndexService faultKnowledgeIndexService;

    public List<EquipmentFaultDTO> listByEquipment(UUID equipmentId, UUID workspaceId) {
        validateEquipmentInWorkspace(equipmentId, workspaceId);
        return faultRepository.findByEquipmentId(equipmentId)
            .stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
    }

    @Transactional
    public EquipmentFaultDTO create(EquipmentFaultDTO dto, UUID workspaceId) {
        validateEquipmentInWorkspace(dto.getEquipmentId(), workspaceId);
        EquipmentFault fault = new EquipmentFault();
        fault.setEquipmentId(dto.getEquipmentId());
        fault.setTitle(dto.getTitle());
        fault.setDescription(dto.getDescription());
        fault.setFaultType(dto.getFaultType());
        fault.setSeverity(dto.getSeverity());
        fault.setOccurredAt(dto.getOccurredAt());
        fault.setStatus("open");
        EquipmentFault saved = faultRepository.save(fault);
 faultKnowledgeIndexService.indexFault(workspaceId, saved);
 return toDTO(saved);
    }

    @Transactional
    public EquipmentFaultDTO update(UUID id, EquipmentFaultDTO dto, UUID workspaceId) {
        EquipmentFault fault = faultRepository.findById(id).orElseThrow();
        validateEquipmentInWorkspace(fault.getEquipmentId(), workspaceId);
        fault.setTitle(dto.getTitle());
        fault.setDescription(dto.getDescription());
        fault.setSolution(dto.getSolution());
        fault.setResolvedAt(dto.getResolvedAt());
        fault.setStatus(dto.getStatus());
        EquipmentFault saved = faultRepository.save(fault);
        faultKnowledgeIndexService.indexFault(workspaceId, saved);
        return toDTO(saved);
    }

    private void validateEquipmentInWorkspace(UUID equipmentId, UUID workspaceId) {
        boolean exists = equipmentRepository.findByIdAndWorkspaceId(equipmentId, workspaceId).isPresent();
        if (!exists) {
            throw new IllegalArgumentException("equipment does not belong to workspace");
        }
    }

    private EquipmentFaultDTO toDTO(EquipmentFault fault) {
        EquipmentFaultDTO dto = new EquipmentFaultDTO();
        dto.setId(fault.getId());
        dto.setEquipmentId(fault.getEquipmentId());
        dto.setTitle(fault.getTitle());
        dto.setDescription(fault.getDescription());
        dto.setFaultType(fault.getFaultType());
        dto.setSeverity(fault.getSeverity());
        dto.setOccurredAt(fault.getOccurredAt());
        dto.setResolvedAt(fault.getResolvedAt());
        dto.setSolution(fault.getSolution());
        dto.setStatus(fault.getStatus());
        return dto;
    }
}
