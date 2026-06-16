package com.llmops.knowledge.service;

import com.llmops.knowledge.dto.DiagnosisThresholdConfigDTO;
import com.llmops.knowledge.entity.DiagnosisThresholdConfig;
import com.llmops.knowledge.repository.DiagnosisThresholdConfigRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DiagnosisThresholdService {

    private static final String DEFAULT_FAULT_TYPE = "DEFAULT";

    private final DiagnosisThresholdConfigRepository thresholdConfigRepository;

    public List<DiagnosisThresholdConfigDTO> getConfigs(UUID workspaceId) {
        return thresholdConfigRepository.findByWorkspaceId(workspaceId)
                .stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    public DiagnosisThresholdConfigDTO getConfig(UUID workspaceId, String faultType) {
        return thresholdConfigRepository.findByWorkspaceIdAndFaultType(workspaceId, faultType)
                .or(() -> thresholdConfigRepository.findByWorkspaceIdAndFaultType(workspaceId, DEFAULT_FAULT_TYPE))
                .map(this::toDTO)
                .orElse(null);
    }

    @Transactional
    public void updateConfig(UUID workspaceId, String faultType, BigDecimal autoThreshold,
                             BigDecimal humanThreshold, String description) {
        DiagnosisThresholdConfig config = thresholdConfigRepository
                .findByWorkspaceIdAndFaultType(workspaceId, faultType)
                .orElseGet(() -> {
                    DiagnosisThresholdConfig newConfig = new DiagnosisThresholdConfig();
                    newConfig.setWorkspaceId(workspaceId);
                    newConfig.setFaultType(faultType);
                    return newConfig;
                });

        config.setAutoExecuteThreshold(autoThreshold);
        config.setHumanApprovalThreshold(humanThreshold);
        config.setDescription(description);
        config.setUpdatedAt(LocalDateTime.now());

        thresholdConfigRepository.save(config);
    }

    private DiagnosisThresholdConfigDTO toDTO(DiagnosisThresholdConfig config) {
        DiagnosisThresholdConfigDTO dto = new DiagnosisThresholdConfigDTO();
        dto.setId(config.getId());
        dto.setWorkspaceId(config.getWorkspaceId());
        dto.setFaultType(config.getFaultType());
        dto.setAutoExecuteThreshold(config.getAutoExecuteThreshold());
        dto.setHumanApprovalThreshold(config.getHumanApprovalThreshold());
        dto.setDescription(config.getDescription());
        dto.setUpdatedAt(config.getUpdatedAt());
        return dto;
    }
}
