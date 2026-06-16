package com.llmops.knowledge.service;

import com.llmops.knowledge.entity.FaultMode;
import com.llmops.knowledge.repository.FaultModeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class FaultModeService {

    private final FaultModeRepository faultModeRepository;
    private final DashScopeEmbeddingService embeddingService;

    public FaultMode create(FaultMode faultMode) {
        String embeddingText = buildEmbeddingText(faultMode);
        try {
            List<Float> vector = embeddingService.embedText(embeddingText);
            faultMode.setEmbedding(vector.toString());
        } catch (Exception e) {
            log.warn("Failed to generate embedding for fault mode: {}", e.getMessage());
        }
        return faultModeRepository.save(faultMode);
    }

    public List<FaultMode> listByWorkspace(UUID workspaceId) {
        return faultModeRepository.findByWorkspaceIdOrderByRpnDesc(workspaceId);
    }

    public List<FaultMode> listByEquipmentType(UUID workspaceId, String equipmentType) {
        return faultModeRepository.findByWorkspaceIdAndEquipmentType(workspaceId, equipmentType);
    }

    public List<FaultMode> getHighRiskModes(UUID workspaceId, int minRpn) {
        return faultModeRepository.findByWorkspaceIdAndRpnGreaterThanEqual(workspaceId, minRpn);
    }

    public List<FaultMode> matchByDescription(UUID workspaceId, String description, int limit) {
        try {
            List<Float> queryVector = embeddingService.embedQuery(description);
            String queryEmbedding = queryVector.toString();
            return faultModeRepository.findSimilarByEmbedding(workspaceId, queryEmbedding, limit);
        } catch (Exception e) {
            log.error("Failed to match fault modes by description: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private String buildEmbeddingText(FaultMode fm) {
        StringBuilder sb = new StringBuilder();
        if (fm.getName() != null) sb.append(fm.getName()).append(" ");
        if (fm.getSymptom() != null) sb.append(fm.getSymptom()).append(" ");
        if (fm.getFailureMechanism() != null) sb.append(fm.getFailureMechanism()).append(" ");
        if (fm.getComponent() != null) sb.append(fm.getComponent()).append(" ");
        if (fm.getEquipmentType() != null) sb.append(fm.getEquipmentType());
        return sb.toString().trim();
    }
}
