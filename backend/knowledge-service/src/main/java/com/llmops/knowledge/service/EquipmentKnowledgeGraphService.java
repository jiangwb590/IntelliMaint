package com.llmops.knowledge.service;

import com.llmops.knowledge.entity.*;
import com.llmops.knowledge.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class EquipmentKnowledgeGraphService {

    private final EquipmentComponentRepository componentRepository;
    private final ComponentFaultRelationRepository relationRepository;
    private final FaultModeRepository faultModeRepository;
    private final MaintenanceRecordRepository maintenanceRecordRepository;

    public record KnowledgeGraphDTO(
            UUID equipmentId,
            List<ComponentDTO> components,
            List<FaultModeDTO> relatedFaultModes,
            List<MaintenanceRecordDTO> recentMaintenance
    ) {}

    public record ComponentDTO(UUID id, String name, String category, String criticalityLevel,
                               List<FaultModeDTO> associatedFaultModes) {}

    public record FaultModeDTO(UUID id, String name, String code, String symptom,
                               Integer rpn, Double probability, String recommendedAction) {}

    public record MaintenanceRecordDTO(UUID id, String maintenanceType, String description,
                                       String technician, String result, java.time.LocalDateTime maintenanceDate) {}

    public KnowledgeGraphDTO getEquipmentKnowledgeGraph(UUID equipmentId) {
        List<EquipmentComponent> components = componentRepository.findByEquipmentId(equipmentId);

        List<UUID> componentIds = components.stream()
                .map(EquipmentComponent::getId)
                .collect(Collectors.toList());

        List<ComponentFaultRelation> relations = componentIds.isEmpty() ?
                Collections.emptyList() : relationRepository.findByComponentIdIn(componentIds);

        Set<UUID> faultModeIds = relations.stream()
                .map(ComponentFaultRelation::getFaultModeId)
                .collect(Collectors.toSet());

        List<FaultMode> faultModes = faultModeIds.isEmpty() ?
                Collections.emptyList() : faultModeRepository.findAllById(faultModeIds);

        Map<UUID, FaultMode> faultModeMap = faultModes.stream()
                .collect(Collectors.toMap(FaultMode::getId, fm -> fm));

        Map<UUID, List<ComponentFaultRelation>> relationsByComponent = relations.stream()
                .collect(Collectors.groupingBy(ComponentFaultRelation::getComponentId));

        List<ComponentDTO> componentDTOs = components.stream().map(comp -> {
            List<ComponentFaultRelation> compRelations = relationsByComponent.getOrDefault(comp.getId(), Collections.emptyList());
            List<FaultModeDTO> fmDTOs = compRelations.stream()
                    .filter(r -> faultModeMap.containsKey(r.getFaultModeId()))
                    .map(r -> {
                        FaultMode fm = faultModeMap.get(r.getFaultModeId());
                        return new FaultModeDTO(fm.getId(), fm.getName(), fm.getCode(),
                                fm.getSymptom(), fm.getRpn(), r.getProbabilityWeight(),
                                fm.getRecommendedAction());
                    })
                    .sorted(Comparator.comparingInt((FaultModeDTO f) -> f.rpn() != null ? f.rpn() : 0).reversed())
                    .collect(Collectors.toList());
            return new ComponentDTO(comp.getId(), comp.getName(), comp.getCategory(),
                    comp.getCriticalityLevel(), fmDTOs);
        }).collect(Collectors.toList());

        List<FaultModeDTO> allFaultModes = faultModes.stream()
                .map(fm -> new FaultModeDTO(fm.getId(), fm.getName(), fm.getCode(),
                        fm.getSymptom(), fm.getRpn(), null, fm.getRecommendedAction()))
                .sorted(Comparator.comparingInt((FaultModeDTO f) -> f.rpn() != null ? f.rpn() : 0).reversed())
                .collect(Collectors.toList());

        List<MaintenanceRecord> records = maintenanceRecordRepository
                .findByEquipmentIdOrderByMaintenanceDateDesc(equipmentId);
        List<MaintenanceRecordDTO> maintenanceDTOs = records.stream()
                .limit(20)
                .map(r -> new MaintenanceRecordDTO(r.getId(), r.getMaintenanceType(),
                        r.getDescription(), r.getTechnician(), r.getResult(), r.getMaintenanceDate()))
                .collect(Collectors.toList());

        return new KnowledgeGraphDTO(equipmentId, componentDTOs, allFaultModes, maintenanceDTOs);
    }

    public List<FaultModeDTO> findPossibleFaultModesBySymptom(UUID workspaceId, String symptom) {
        List<FaultMode> matched = faultModeRepository.findByWorkspaceIdOrderByRpnDesc(workspaceId);
        return matched.stream()
                .filter(fm -> fm.getSymptom() != null && fm.getSymptom().toLowerCase().contains(symptom.toLowerCase()))
                .map(fm -> new FaultModeDTO(fm.getId(), fm.getName(), fm.getCode(),
                        fm.getSymptom(), fm.getRpn(), null, fm.getRecommendedAction()))
                .limit(10)
                .collect(Collectors.toList());
    }
}
