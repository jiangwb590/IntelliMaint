package com.llmops.knowledge.service;

import com.llmops.knowledge.dto.SparePartDTO;
import com.llmops.knowledge.entity.SparePart;
import com.llmops.knowledge.repository.EquipmentRepository;
import com.llmops.knowledge.repository.SparePartRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SparePartService {

    private final SparePartRepository partRepository;
    private final EquipmentRepository equipmentRepository;

    public List<SparePartDTO> listByEquipment(UUID equipmentId, UUID workspaceId) {
        validateEquipmentInWorkspace(equipmentId, workspaceId);
        return partRepository.findByEquipmentId(equipmentId)
            .stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
    }

    @Transactional
    public SparePartDTO create(SparePartDTO dto, UUID workspaceId) {
        validateEquipmentInWorkspace(dto.getEquipmentId(), workspaceId);
        SparePart part = new SparePart();
        part.setEquipmentId(dto.getEquipmentId());
        part.setName(dto.getName());
        part.setPartNumber(dto.getPartNumber());
        part.setSupplier(dto.getSupplier());
        part.setPrice(dto.getPrice());
        part.setStockQuantity(dto.getStockQuantity());
        part.setMinQuantity(dto.getMinQuantity());
        part.setDescription(dto.getDescription());
        return toDTO(partRepository.save(part));
    }

    @Transactional
    public SparePartDTO update(UUID id, SparePartDTO dto, UUID workspaceId) {
        SparePart part = partRepository.findById(id).orElseThrow();
        validateEquipmentInWorkspace(part.getEquipmentId(), workspaceId);
        part.setName(dto.getName());
        part.setPartNumber(dto.getPartNumber());
        part.setSupplier(dto.getSupplier());
        part.setPrice(dto.getPrice());
        part.setStockQuantity(dto.getStockQuantity());
        part.setMinQuantity(dto.getMinQuantity());
        part.setDescription(dto.getDescription());
        return toDTO(partRepository.save(part));
    }

    private void validateEquipmentInWorkspace(UUID equipmentId, UUID workspaceId) {
        boolean exists = equipmentRepository.findByIdAndWorkspaceId(equipmentId, workspaceId).isPresent();
        if (!exists) {
            throw new IllegalArgumentException("equipment does not belong to workspace");
        }
    }

    private SparePartDTO toDTO(SparePart part) {
        SparePartDTO dto = new SparePartDTO();
        dto.setId(part.getId());
        dto.setEquipmentId(part.getEquipmentId());
        dto.setName(part.getName());
        dto.setPartNumber(part.getPartNumber());
        dto.setSupplier(part.getSupplier());
        dto.setPrice(part.getPrice());
        dto.setStockQuantity(part.getStockQuantity());
        dto.setMinQuantity(part.getMinQuantity());
        dto.setDescription(part.getDescription());
        return dto;
    }
}
